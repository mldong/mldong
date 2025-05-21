package com.mldong;

import com.mldong.util.LowCodeServiceUtil;
import org.junit.jupiter.api.Test;

public class LowcodeUtilTest extends BaseJunit{
    @Test
    public void testDictLabelToValue() {
        String label = "男";
        for (int i = 0; i < 10; i++) {
            if (i%2 == 0) {
                label = "男";
            } else {
                label = "女";
            }
            Object value = LowCodeServiceUtil.dictLabelToValue("sex", label);
            System.out.println(value);
        }

    }
    @Test
    public void testDictValueToLabel() {
        String value = "1";
        for (int i = 0; i < 10; i++) {
            if (i%2 == 0) {
                value = "1";
            } else {
                value = "2";
            }
            String label = LowCodeServiceUtil.dictValueToLabel("sex", value);
            System.out.println(label);
        }

    }
}
