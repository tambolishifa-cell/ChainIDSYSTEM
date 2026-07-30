package com.enterprise.groupmanagement.model;

import java.sql.Timestamp;

/**
 * Group
 * ------------------------------------------------------------
 * JavaBean representing a row in the {@code group_master} table.
 * This is the top level of the hierarchy:
 *
 *      Group -> Chain -> Brand -> Outlet -> Customer
 *
 * A JavaBean must have:
 *   1. A public no-arg constructor
 *   2. Private fields
 *   3. Public getters/setters following the getX()/setX() convention
 *   4. Be Serializable in a full enterprise app (omitted here for
 *      brevity, but can be added by implementing java.io.Serializable
 *      if the object needs to be stored in an HttpSession or passed
 *      across a distributed environment).
 */
public class Group {

    private long groupId;
    private String groupName;
    private boolean active;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    /** No-arg constructor - required by the JavaBean contract. */
    public Group() {
    }

    /** Convenience constructor used when creating a new Group before it has an ID. */
    public Group(String groupName, boolean active) {
        this.groupName = groupName;
        this.active = active;
    }

    /** Full constructor - typically used by the DAO layer when mapping a ResultSet row. */
    public Group(long groupId, String groupName, boolean active,
                 Timestamp createdAt, Timestamp updatedAt) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.active = active;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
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

    @Override
    public String toString() {
        return "Group{" +
                "groupId=" + groupId +
                ", groupName='" + groupName + '\'' +
                ", active=" + active +
                '}';
    }
}
