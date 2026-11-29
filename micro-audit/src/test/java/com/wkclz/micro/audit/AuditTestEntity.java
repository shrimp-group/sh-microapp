package com.wkclz.micro.audit;

import com.wkclz.core.base.BaseEntity;

/**
 * 审计模块单测专用实体：故意包含抛异常 getter、带参 getter 与缺失 getter，
 * 用于覆盖 AuditCompareUtil 与 AuditImpl.getLogPage 的反射容错分支，不参与业务。
 */
public class AuditTestEntity extends BaseEntity {

    private String name;
    private String legacy;
    private String changed;
    private String added;
    private String removed;
    private String blank;
    private String noGetter;
    private String boom;
    private String weird;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLegacy() {
        return legacy;
    }

    public void setLegacy(String legacy) {
        this.legacy = legacy;
    }

    public String getChanged() {
        return changed;
    }

    public void setChanged(String changed) {
        this.changed = changed;
    }

    public String getAdded() {
        return added;
    }

    public void setAdded(String added) {
        this.added = added;
    }

    public String getRemoved() {
        return removed;
    }

    public void setRemoved(String removed) {
        this.removed = removed;
    }

    public String getBlank() {
        return blank;
    }

    public void setBlank(String blank) {
        this.blank = blank;
    }

    public String getBoom() {
        throw new IllegalStateException("boom getter");
    }

    /**
     * 故意带参数：BeanUtil 按方法名匹配 getter，反射 invoke 无参调用时
     * 抛 IllegalArgumentException，覆盖 AuditImpl 的 catch (Exception ex) 分支
     */
    public String getWeird(int unusedParam) {
        return "never invoked";
    }

}
