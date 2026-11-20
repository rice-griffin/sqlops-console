package cn.ricegriffin.sqlops.audit;

/** 语句类型，审核规则按类型决定是否需要生效。 */
public enum SqlType {
    SELECT, INSERT, UPDATE, DELETE, DDL, OTHER
}
