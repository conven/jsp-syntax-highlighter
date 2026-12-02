package com.backendlab.jsp;

import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.PlainSyntaxHighlighter;
import com.intellij.openapi.fileTypes.SyntaxHighlighter;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MyBatisColorSettingsPage implements ColorSettingsPage {

    private static final AttributesDescriptor[] DESCRIPTORS = new AttributesDescriptor[]{
            new AttributesDescriptor("Keyword", JspHighlightColors.SQL_KEYWORD),
            new AttributesDescriptor("Function", JspHighlightColors.SQL_FUNCTION),
            new AttributesDescriptor("String", JspHighlightColors.SQL_STRING),
            new AttributesDescriptor("Number", JspHighlightColors.SQL_NUMBER),
            new AttributesDescriptor("Comment", JspHighlightColors.SQL_COMMENT),
            new AttributesDescriptor("Parameter #{...}", JspHighlightColors.SQL_PARAMETER),
            new AttributesDescriptor("Text substitution ${...}", JspHighlightColors.SQL_SUBSTITUTION),
    };

    private static final String PLAIN_DEMO = """
            <mapper namespace="com.example.mapper.CouponMapper">
                <select id="findAll" resultType="com.example.dto.CouponDto">
                    SELECT co.coupon_id, co.coupon_name, COUNT(*) AS used_count
                      FROM tb_coupon co
                      LEFT JOIN tb_store s ON co.store_id = s.store_id
                     WHERE co.is_deleted = 0
                    <if test="keyword != null and keyword != ''">
                       AND co.coupon_name LIKE CONCAT('%', #{keyword}, '%')
                    </if>
                     ORDER BY ${sortColumn} DESC  -- column name is pasted as-is
                     LIMIT #{limit} OFFSET #{offset}
                </select>
                <update id="expire">
                    UPDATE tb_coupon SET status = 'EXPIRED', updated_at = NOW()
                     WHERE expire_date <![CDATA[ < ]]> CURRENT_DATE
                </update>
            </mapper>
            """;

    private static final Pattern STATEMENT = Pattern.compile(
            "<(select|insert|update|delete|sql)\\b[^>]*>([\\s\\S]*?)</\\1>");
    private static final Pattern MARKUP = Pattern.compile("<[^>]*>|<!\\[CDATA\\[|]]>");
    private static final Pattern TEST = Pattern.compile("\\btest=\"([^\"]*)\"");
    private static final Pattern OGNL = Pattern.compile("('[^']*')|\\b(and|or|null)\\b");

    private static final Map<String, TextAttributesKey> TAGS = new LinkedHashMap<>();
    private static final String DEMO_TEXT;

    static {
        for (int i = 0; i < DESCRIPTORS.length; i++) {
            TAGS.put("mybatis_hl_" + i, DESCRIPTORS[i].getKey());
        }
        DEMO_TEXT = JspColorSettingsPage.markup(PLAIN_DEMO, TAGS, sink -> {
            Matcher statement = STATEMENT.matcher(PLAIN_DEMO);
            while (statement.find()) {
                boolean[] mask = new boolean[PLAIN_DEMO.length()];
                Matcher markup = MARKUP.matcher(PLAIN_DEMO).region(statement.start(2), statement.end(2));
                while (markup.find()) {
                    for (int i = markup.start(); i < markup.end(); i++) {
                        mask[i] = true;
                    }
                }
                SqlHighlighter.highlight(PLAIN_DEMO, statement.start(2), statement.end(2), mask, sink);
            }
            Matcher test = TEST.matcher(PLAIN_DEMO);
            while (test.find()) {
                Matcher token = OGNL.matcher(PLAIN_DEMO).region(test.start(1), test.end(1));
                while (token.find()) {
                    if (token.group(1) != null) {
                        sink.add(token.start(1), token.end(1), JspHighlightColors.SQL_STRING);
                    } else {
                        sink.add(token.start(2), token.end(2), JspHighlightColors.SQL_KEYWORD);
                    }
                }
            }
        });
    }

    @Nullable
    @Override
    public Icon getIcon() {
        return null;
    }

    @NotNull
    @Override
    public SyntaxHighlighter getHighlighter() {
        return new PlainSyntaxHighlighter();
    }

    @NotNull
    @Override
    public String getDemoText() {
        return DEMO_TEXT;
    }

    @Nullable
    @Override
    public Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap() {
        return TAGS;
    }

    @NotNull
    @Override
    public AttributesDescriptor @NotNull [] getAttributeDescriptors() {
        return DESCRIPTORS;
    }

    @NotNull
    @Override
    public ColorDescriptor @NotNull [] getColorDescriptors() {
        return ColorDescriptor.EMPTY_ARRAY;
    }

    @NotNull
    @Override
    public String getDisplayName() {
        return "MyBatis SQL";
    }
}
