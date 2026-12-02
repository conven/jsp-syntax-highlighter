package com.backendlab.jsp;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

public class MyBatisHighlightTest extends BasePlatformTestCase {

    private List<String> highlights(String fileName, String text) {
        myFixture.configureByText(fileName, text);
        List<String> out = new ArrayList<>();
        for (HighlightInfo i : myFixture.doHighlighting()) {
            if (i.forcedTextAttributesKey != null && i.forcedTextAttributesKey.getExternalName().startsWith("MYBATIS_")) {
                out.add(text.substring(i.getStartOffset(), i.getEndOffset()) + " "
                        + i.forcedTextAttributesKey.getExternalName().replace("MYBATIS_", ""));
            }
        }
        return out;
    }

    private static void assertHas(List<String> spans, String... expected) {
        for (String e : expected) {
            assertTrue("missing <" + e + "> in " + spans, spans.contains(e));
        }
    }

    private static final String MAPPER = """
            <?xml version="1.0" encoding="UTF-8"?>
            <!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
            <mapper namespace="com.example.CouponMapper">
                <select id="findAll" resultType="CouponDto">
                    SELECT co.coupon_id, COUNT(*) AS cnt
                      FROM tb_coupon co
                      LEFT JOIN tb_store s ON co.store_id = s.store_id
                     WHERE co.is_deleted = 0
                    <if test="keyword != null and keyword != ''">
                       AND co.name LIKE CONCAT('%', #{keyword}, '%')
                    </if>
                     ORDER BY ${sort} DESC -- pasted as-is
                     LIMIT #{limit} OFFSET #{offset}
                </select>
                <update id="expire">
                    UPDATE tb_coupon SET status = 'EXPIRED', updated_at = NOW()
                     WHERE expire_date <![CDATA[ < ]]> CURRENT_DATE AND note = 'it''s'
                </update>
            </mapper>
            """;

    public void testStatementSqlIsHighlighted() {
        List<String> s = highlights("CouponMapper.xml", MAPPER);
        assertHas(s, "SELECT SQL_KEYWORD", "COUNT SQL_FUNCTION", "AS SQL_KEYWORD", "LEFT SQL_KEYWORD",
                "JOIN SQL_KEYWORD", "0 SQL_NUMBER", "AND SQL_KEYWORD", "LIKE SQL_KEYWORD", "CONCAT SQL_FUNCTION",
                "'%' SQL_STRING", "#{keyword} PARAMETER", "${sort} SUBSTITUTION", "-- pasted as-is SQL_COMMENT",
                "#{limit} PARAMETER", "UPDATE SQL_KEYWORD", "'EXPIRED' SQL_STRING", "NOW SQL_FUNCTION",
                "'it''s' SQL_STRING");
        // column names and aliases stay plain; markup outside statements is untouched
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.startsWith("coupon_id") || x.startsWith("status ")));
        assertFalse(s.toString(), s.stream().anyMatch(x -> x.startsWith("CDATA") || x.startsWith("<!")));
    }

    public void testTestConditions() {
        List<String> s = highlights("CouponMapper.xml", MAPPER);
        assertHas(s, "null SQL_KEYWORD", "and SQL_KEYWORD", "'' SQL_STRING");
    }

    public void testOtherXmlFilesAreUntouched() {
        assertEmpty(highlights("pom.xml", """
                <project><select>SELECT 1 FROM dual</select></project>
                """));
    }

    public void testColorSettingsDemo() {
        String demo = new MyBatisColorSettingsPage().getDemoText();
        assertTrue(demo, demo.contains(">SELECT</"));
        assertTrue(demo, demo.contains(">${sortColumn}</"));
        assertTrue(demo, demo.contains(">#{keyword}</"));
    }
}
