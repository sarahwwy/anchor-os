package com.anchoros.search;

import java.util.List;

/**
 * 全局搜索的一个数据源（对应一张表）。
 * 所有 SQL 片段均为代码内常量，用户输入只作为 LIKE 参数传入，不会拼接到 SQL。
 *
 * @param key        模块标识（前端分组 / 过滤用）
 * @param label      模块中文名
 * @param table      表名
 * @param titleExpr  标题 SQL 表达式
 * @param dateExpr   日期 SQL 表达式（需可转为 DATE）
 * @param searchCols 参与关键词匹配、并用于生成命中片段的列
 * @param linkPrefix 前端跳转链接前缀，最终为 linkPrefix + "/" + id
 */
public record SearchSource(
        String key,
        String label,
        String table,
        String titleExpr,
        String dateExpr,
        List<String> searchCols,
        String linkPrefix
) {
}
