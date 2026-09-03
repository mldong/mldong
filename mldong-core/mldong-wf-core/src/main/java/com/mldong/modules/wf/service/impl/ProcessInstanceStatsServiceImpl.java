package com.mldong.modules.wf.service.impl;

import com.mldong.exception.ServiceException;
import com.mldong.modules.wf.enums.err.WfErrEnum;
import com.mldong.modules.wf.mapper.ProcessInstanceStatsMapper;
import com.mldong.modules.wf.service.ProcessInstanceStatsService;
import com.mldong.modules.wf.vo.StatsGroupRowVO;
import com.mldong.modules.wf.vo.StatsOverviewVO;
import com.mldong.modules.wf.vo.StatsTrendBucketVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * <p>
 * 流程实例统计服务实现（stats 三 action）。
 * 全部纯列聚合（mapper SQL），不读 variable JSON；rate 保留 4 位小数，时长到秒。
 * </p>
 *
 * @author mldong
 * @since 2026-09-03
 */
@Service
@RequiredArgsConstructor
public class ProcessInstanceStatsServiceImpl implements ProcessInstanceStatsService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** overview 缺省 stateIn（剔除 99 废弃） */
    private static final List<Integer> DEFAULT_STATE_IN = Arrays.asList(10, 20, 30, 40, 45, 50);
    /** group 默认 Top N */
    private static final int DEFAULT_LIMIT = 10;
    /** trend 桶数上限（防超大跨度 OOM） */
    private static final int MAX_BUCKETS = 50000;
    private static final Set<String> VALID_GRANULARITY = new HashSet<>(Arrays.asList("hour", "day", "week", "month"));
    private static final Set<String> VALID_DIMENSION = new HashSet<>(
            Arrays.asList("state", "define", "category", "approver", "applicant",
                    "node", "stuckNode", "stuckApprover", "durationBucket"));

    private final ProcessInstanceStatsMapper statsMapper;

    // ==================== overview ====================

    @Override
    public StatsOverviewVO overview(String start, String end, List<Integer> stateIn) {
        List<Integer> states = (stateIn == null || stateIn.isEmpty()) ? DEFAULT_STATE_IN : stateIn;

        // 实例按 state 计数
        Map<Integer, Integer> stateCount = new HashMap<>();
        for (Map<String, Object> row : statsMapper.countInstanceByState(start, end, states)) {
            stateCount.put(toInt(row.get("state")), toInt(row.get("cnt")));
        }

        int inProgress = stateCount.getOrDefault(10, 0);
        int completed = stateCount.getOrDefault(20, 0);
        int rejected = stateCount.getOrDefault(45, 0);
        int withdrawn = stateCount.getOrDefault(30, 0);
        int suspended = stateCount.getOrDefault(50, 0);
        int total = 0;
        for (Integer s : states) {
            total += stateCount.getOrDefault(s, 0);
        }

        StatsOverviewVO vo = new StatsOverviewVO();
        vo.setTotal(total);
        vo.setInProgress(inProgress);
        vo.setCompleted(completed);
        vo.setRejected(rejected);
        vo.setWithdrawn(withdrawn);
        vo.setSuspended(suspended);
        vo.setTodayNew(statsMapper.countTodayNew());
        Integer avg = statsMapper.avgCompletedInstanceDurationSeconds(start, end);
        vo.setAvgDurationSeconds(avg == null ? 0 : avg);
        vo.setRejectRate(round4((double) rejected / Math.max(1, completed + rejected)));
        vo.setPendingTaskCount(statsMapper.countPendingTask());
        vo.setOverdueTaskCount(statsMapper.countOverdueTask());

        Map<String, Object> ct = statsMapper.countCompletedTask();
        long totalDone = toLong(ct.get("total"));
        long countersign = toLong(ct.get("countersign"));
        long onTime = toLong(ct.get("ontime"));
        long onTimeDenom = toLong(ct.get("ontimedenom"));
        vo.setCountersignRate(round4((double) countersign / Math.max(1, totalDone)));
        vo.setOnTimeRate(round4((double) onTime / Math.max(1, onTimeDenom)));
        return vo;
    }

    // ==================== trend ====================

    @Override
    public List<StatsTrendBucketVO> trend(String start, String end, String granularity) {
        if (start == null || start.trim().isEmpty() || end == null || end.trim().isEmpty()
                || granularity == null || granularity.trim().isEmpty()) {
            throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM);
        }
        String g = granularity.trim().toLowerCase();
        if (!VALID_GRANULARITY.contains(g)) {
            throw new ServiceException(WfErrEnum.STATS_INVALID_GRANULARITY);
        }
        LocalDateTime st;
        LocalDateTime en;
        try {
            st = LocalDateTime.parse(start.trim(), FMT);
            en = LocalDateTime.parse(end.trim(), FMT);
        } catch (Exception e) {
            throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM);
        }
        if (st.isAfter(en)) {
            st = en;
        }

        List<String> buckets = enumerateBuckets(g, st, en);

        // 两序列各自分桶后按 bucket 对齐合并（非 join）
        Map<String, Integer> startedMap = new HashMap<>();
        for (Map<String, Object> row : statsMapper.countInstanceStartedByBucket(start, end, g)) {
            startedMap.put(str(row.get("bucket")), toInt(row.get("started")));
        }
        Map<String, Integer> finishedMap = new HashMap<>();
        for (Map<String, Object> row : statsMapper.countTaskFinishedByBucket(start, end, g)) {
            finishedMap.put(str(row.get("bucket")), toInt(row.get("finished")));
        }

        List<StatsTrendBucketVO> result = new ArrayList<>(buckets.size());
        for (String b : buckets) {
            StatsTrendBucketVO vo = new StatsTrendBucketVO();
            vo.setBucket(b);
            vo.setStarted(startedMap.getOrDefault(b, 0));
            vo.setFinished(finishedMap.getOrDefault(b, 0));
            result.add(vo);
        }
        return result;
    }

    /** 按 granularity 连续枚举 start→end 的桶键（补 0 的骨架），格式与 mapper SQL 的 date_format 一致。 */
    private List<String> enumerateBuckets(String g, LocalDateTime st, LocalDateTime en) {
        List<String> out = new ArrayList<>();
        switch (g) {
            case "hour": {
                long hours = ChronoUnit.HOURS.between(st, en) + 1;
                if (hours > MAX_BUCKETS) {
                    throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM.getCode(), "时间跨度过大，请缩小 hour 粒度范围");
                }
                LocalDateTime cur = st.truncatedTo(ChronoUnit.HOURS);
                LocalDateTime stop = en;
                while (!cur.isAfter(stop)) {
                    out.add(cur.getYear() + "-" + pad(cur.getMonthValue()) + "-" + pad(cur.getDayOfMonth())
                            + " " + pad(cur.getHour()) + ":00");
                    cur = cur.plusHours(1);
                }
                break;
            }
            case "day": {
                LocalDate cur = st.toLocalDate();
                LocalDate stop = en.toLocalDate();
                if (ChronoUnit.DAYS.between(cur, stop) + 1 > MAX_BUCKETS) {
                    throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM.getCode(), "时间跨度过大");
                }
                while (!cur.isAfter(stop)) {
                    out.add(cur.getYear() + "-" + pad(cur.getMonthValue()) + "-" + pad(cur.getDayOfMonth()));
                    cur = cur.plusDays(1);
                }
                break;
            }
            case "week": {
                LocalDate cur = st.toLocalDate();
                LocalDate stop = en.toLocalDate();
                int approxWeeks = (int) (ChronoUnit.DAYS.between(cur, stop) / 7) + 2;
                if (approxWeeks > MAX_BUCKETS) {
                    throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM.getCode(), "时间跨度过大");
                }
                while (!cur.isAfter(stop)) {
                    out.add(weekKey(cur));
                    cur = cur.plusWeeks(1);
                }
                break;
            }
            case "month": {
                YearMonth cur = YearMonth.from(st.toLocalDate());
                YearMonth stop = YearMonth.from(en.toLocalDate());
                if (ChronoUnit.MONTHS.between(cur, stop) + 1 > MAX_BUCKETS) {
                    throw new ServiceException(WfErrEnum.STATS_MISSING_PARAM.getCode(), "时间跨度过大");
                }
                while (!cur.isAfter(stop)) {
                    out.add(cur.getYear() + "-" + pad(cur.getMonthValue()));
                    cur = cur.plusMonths(1);
                }
                break;
            }
            default:
                throw new ServiceException(WfErrEnum.STATS_INVALID_GRANULARITY);
        }
        return out;
    }

    /** ISO 周键：yyyy-'W'ww，与 SQL concat(date_format('%x'), '-W', lpad('%v',2,'0')) 一致。 */
    private String weekKey(LocalDate d) {
        int weekYear = d.get(IsoFields.WEEK_BASED_YEAR);
        int weekNo = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        return String.format("%04d-W%02d", weekYear, weekNo);
    }

    // ==================== group ====================

    @Override
    public List<StatsGroupRowVO> group(String dimension, String start, String end, Integer limit) {
        if (dimension == null || !VALID_DIMENSION.contains(dimension)) {
            throw new ServiceException(WfErrEnum.STATS_INVALID_DIMENSION);
        }
        int lim = (limit == null || limit <= 0) ? DEFAULT_LIMIT : limit;

        List<StatsGroupRowVO> rows = new ArrayList<>();
        if ("stuckApprover".equals(dimension)) {
            // 实时快照：进行中任务经 actor 表展开，每 actor 一行，label 空（前端查用户表）
            for (Map<String, Object> r : statsMapper.groupByStuckApprover(lim)) {
                StatsGroupRowVO vo = new StatsGroupRowVO();
                vo.setKey(str(r.get("key")));
                vo.setLabel(null);
                vo.setCount(toInt(r.get("count")));
                vo.setAvgDurationSeconds(null);
                rows.add(vo);
            }
            return rows;
        }

        boolean hasAvg = "define".equals(dimension) || "node".equals(dimension);
        for (Map<String, Object> r : statsMapper.groupByDimension(dimension, start, end, lim)) {
            StatsGroupRowVO vo = new StatsGroupRowVO();
            vo.setKey(str(r.get("key")));
            vo.setLabel(str(r.get("label")));
            vo.setCount(toInt(r.get("count")));
            vo.setAvgDurationSeconds(hasAvg ? toIntOrNull(r.get("avgseconds")) : null);
            rows.add(vo);
        }
        return rows;
    }

    // ==================== 工具 ====================

    /** rate 保留 4 位小数。 */
    private double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static int toInt(Object o) {
        return o == null ? 0 : ((Number) o).intValue();
    }

    private static Integer toIntOrNull(Object o) {
        return o == null ? null : ((Number) o).intValue();
    }

    private static long toLong(Object o) {
        return o == null ? 0L : ((Number) o).longValue();
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String pad(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}
