package com.enterprise.groupmanagement.model;

import java.sql.Timestamp;

/**
 * Chain
 * ------------------------------------------------------------
 * JavaBean representing a row in the {@code chain} table.
 * Every Chain belongs to exactly one Group (groupId is the FK).
 *
 * Note the extra {@code groupName} field: it is NOT a column on
 * the chain table itself. It is populated only when the DAO runs
 * a JOIN against group_master (e.g. for the dashboard listing),
 * so the JSP can display the group's name without a second query
 * or a scriptlet lookup. When a Chain object is built purely from
 * form input (Add/Edit), groupName will simply be null - that is
 * expected and fine, since only groupId is written back to the DB.
 */
public class Chain {

    private long chainId;
    private long groupId;
    private String companyName;
    private String gstnNo;
    private boolean active;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    /** Populated only on read/JOIN queries - see class javadoc above. */
    private String groupName;

    /** No-arg constructor - required by the JavaBean contract. */
    public Chain() {
    }

    /** Convenience constructor used when building a Chain from an Add/Edit form submission. */
    public Chain(long groupId, String companyName, String gstnNo) {
        this.groupId = groupId;
        this.companyName = companyName;
        this.gstnNo = gstnNo;
    }

    public long getChainId() {
        return chainId;
    }

    public void setChainId(long chainId) {
        this.chainId = chainId;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public String getCompanyName() {
        return companyName;
    }

    public void setCompanyName(String companyName) {
        this.companyName = companyName;
    }

    public String getGstnNo() {
        return gstnNo;
    }

    public void setGstnNo(String gstnNo) {
        this.gstnNo = gstnNo;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    @Override
    public String toString() {
        return "Chain{" +
                "chainId=" + chainId +
                ", groupId=" + groupId +
                ", companyName='" + companyName + '\'' +
                ", gstnNo='" + gstnNo + '\'' +
                ", active=" + active +
                '}';
    }
}
