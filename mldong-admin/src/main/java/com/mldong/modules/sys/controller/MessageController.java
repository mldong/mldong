package com.mldong.modules.sys.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.mldong.base.CommonPage;
import com.mldong.base.CommonResult;
import com.mldong.base.IdParam;
import com.mldong.base.IdsParam;
import com.mldong.modules.sys.dto.MessagePageParam;
import com.mldong.modules.sys.dto.MessageParam;
import com.mldong.modules.sys.service.MessageService;
import com.mldong.modules.sys.vo.BizTypeCountVO;
import com.mldong.modules.sys.vo.MessageVO;
import com.mldong.validation.Groups;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
* <p>
    * 站内信 前端控制器
    * </p>
*
* @author mldong
* @since 2026-04-29
*/
@RestController
@Tag(name = "站内信管理")
@RequiredArgsConstructor
public class MessageController {
    private final MessageService messageService;
    /**
     * 添加站内信
     * @param param
     * @return
     */
    @PostMapping("/sys/message/save")
    @Operation(summary = "添加站内信")
    @SaCheckPermission("sys:message:save")
    public CommonResult<?> save(@RequestBody @Validated({Groups.Save.class}) MessageParam param) {
        messageService.save(param);
        return CommonResult.ok();
    }
    /**
     * 删除站内信
     * @param param
     * @return
     */
    @PostMapping("/sys/message/remove")
    @Operation(summary = "删除站内信")
    public CommonResult<?> remove(@RequestBody IdsParam param) {
        messageService.removeBatchByIds(param.getIds());
        return CommonResult.ok();
    }
    /**
     * 修改站内信
     * @param param
     * @return
     */
    @PostMapping("/sys/message/update")
    @Operation(summary = "修改站内信")
    @SaCheckPermission("sys:message:update")
    public CommonResult<?> update(@RequestBody @Validated({Groups.Update.class}) MessageParam param) {
        messageService.update(param);
        return CommonResult.ok();
    }
    /**
     * 查询单个站内信
     * @param param
     * @return
     */
    @PostMapping("/sys/message/detail")
    @Operation(summary = "查询单个站内信")
    public CommonResult<MessageVO> detail(@RequestBody IdParam param) {
        MessageVO message = messageService.findById(param.getId());
        return CommonResult.data(message);
    }
    /**
     *分页查询站内信列表
     * @param param
     * @return
     */
    @PostMapping("/sys/message/page")
    @Operation(summary = "分页查询站内信列表")
    public CommonResult<CommonPage<MessageVO>> page(@RequestBody MessagePageParam param) {
        return CommonResult.data(messageService.page(param));
    }
    /**
     * 设置已读
     * @param param
     * @return
     */
    @PostMapping("/sys/message/setRead")
    @Operation(summary = "设置已读")
    public CommonResult<?> setRead(@RequestBody IdsParam param) {
        messageService.setRead(param.getIds());
        return CommonResult.ok();
    }

    /**
     * 查询当前用户的未读消息数（按 token appCode 端隔离）
     * @return 未读消息数
     */
    @PostMapping("/sys/message/getUnreadCount")
    @Operation(summary = "查询当前用户的未读消息数")
    public CommonResult<Integer> getUnreadCount() {
        return CommonResult.data(messageService.getUnreadCount());
    }

    /**
     * 按 bizType 分组统计当前用户的未读消息数（按 token appCode 端隔离）
     * @return List<BizTypeCountVO>{bizType, count}
     */
    @PostMapping("/sys/message/getUnreadCountGroupByBizType")
    @Operation(summary = "按 bizType 分组查询当前用户的未读消息数")
    public CommonResult<List<BizTypeCountVO>> getUnreadCountGroupByBizType() {
        return CommonResult.data(messageService.getUnreadCountGroupByBizType());
    }
}
