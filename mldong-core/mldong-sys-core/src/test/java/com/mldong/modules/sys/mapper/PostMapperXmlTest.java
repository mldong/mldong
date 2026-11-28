package com.mldong.modules.sys.mapper;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** issues/259 岗位查询 SQL：参数化、关联键、删除过滤与稳定顺序。 */
class PostMapperXmlTest {

    @Test
    void bindsPostCodeAndKeepsExistingUserDeletionSemantics() throws Exception {
        Configuration configuration = new Configuration();
        String resource = "com/mldong/modules/sys/mapper/mapping/PostMapper.xml";
        try (InputStream input = Resources.getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        MappedStatement statement = configuration.getMappedStatement(
                "com.mldong.modules.sys.mapper.PostMapper.selectUserIdsByPostCode");
        String hostileCode = "postA' OR 1=1 --";
        BoundSql boundSql = statement.getBoundSql(Collections.singletonMap("postCode", hostileCode));
        String sql = boundSql.getSql().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);

        assertTrue(sql.contains("from sys_user u"));
        assertTrue(sql.contains("inner join sys_post p on u.post_id = p.id"));
        assertTrue(sql.contains("p.code = ?"));
        assertTrue(sql.contains("p.is_deleted = 0"));
        assertTrue(sql.contains("u.is_deleted = 0"));
        assertTrue(sql.contains("order by u.id asc"));
        assertFalse(sql.contains(hostileCode.toLowerCase(Locale.ROOT)));
        assertFalse(sql.contains("is_locked"));
        assertEquals(1, boundSql.getParameterMappings().size());
        assertEquals("postCode", boundSql.getParameterMappings().get(0).getProperty());
    }
}
