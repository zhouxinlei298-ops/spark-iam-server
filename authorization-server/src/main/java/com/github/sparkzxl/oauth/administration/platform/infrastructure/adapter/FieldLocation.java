package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

/**
 * <p>
 * 历史受保护字段的固定业务表位置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
final class FieldLocation {

    private final String table;
    private final String ownerIdColumn;
    private final String valueColumn;
    private final String attributeFieldCode;

    FieldLocation(String table, String ownerIdColumn, String valueColumn) {
        this(table, ownerIdColumn, valueColumn, null);
    }

    FieldLocation(String table, String ownerIdColumn, String valueColumn, String attributeFieldCode) {
        this.table = table;
        this.ownerIdColumn = ownerIdColumn;
        this.valueColumn = valueColumn;
        this.attributeFieldCode = attributeFieldCode;
    }

    String getTable() {
        return table;
    }

    String getOwnerIdColumn() {
        return ownerIdColumn;
    }

    String getValueColumn() {
        return valueColumn;
    }

    String getAttributeFieldCode() {
        return attributeFieldCode;
    }

    boolean hasAttributeFieldCode() {
        return attributeFieldCode != null;
    }
}
