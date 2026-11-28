package com.mldong.modules.sys.provider;

import com.mldong.modules.sys.mapper.PostMapper;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** issues/259 岗位 API Provider：编码透传、顺序保留与空结果。 */
class PostProviderTest {

    @Test
    void returnsUserIdsAsStringsInMapperOrder() {
        PostMapper mapper = mock(PostMapper.class);
        when(mapper.selectUserIdsByPostCode("postA")).thenReturn(Arrays.asList(9L, 3L, 9L));
        PostProvider provider = new PostProvider(mapper);

        assertEquals(Arrays.asList("9", "3", "9"), provider.findUserIdsByPostCode("postA"));
        verify(mapper).selectUserIdsByPostCode("postA");
    }

    @Test
    void returnsEmptyForNullMapperResult() {
        PostMapper mapper = mock(PostMapper.class);
        when(mapper.selectUserIdsByPostCode("ghost")).thenReturn(null);

        assertEquals(Collections.emptyList(), new PostProvider(mapper).findUserIdsByPostCode("ghost"));
    }

    @Test
    void skipsNullIdsAndReturnsEmptyForEmptyMapperResult() {
        PostMapper mapper = mock(PostMapper.class);
        when(mapper.selectUserIdsByPostCode("postA")).thenReturn(Arrays.asList(null, 7L));
        when(mapper.selectUserIdsByPostCode("empty")).thenReturn(Collections.emptyList());
        PostProvider provider = new PostProvider(mapper);

        assertEquals(Collections.singletonList("7"), provider.findUserIdsByPostCode("postA"));
        assertEquals(Collections.emptyList(), provider.findUserIdsByPostCode("empty"));
    }
}
