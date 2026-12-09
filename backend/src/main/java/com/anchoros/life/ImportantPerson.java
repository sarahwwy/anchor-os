package com.anchoros.life;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 重要人脉与家人好友备忘（生日、偏好、送礼灵感、联系周期提醒）。
 */
@TableName("important_people")
public class ImportantPerson {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** FAMILY / FRIEND / DOCTOR / COLLEAGUE / OTHER */
    private String relationship = "FRIEND";

    /** MM-DD 或 YYYY-MM-DD */
    private String birthday;
    private String phone;
    private String preferences;
    private LocalDate lastContactDate;
    private Integer contactIntervalDays;
    private String giftNotes;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRelationship() { return relationship; }
    public void setRelationship(String relationship) { this.relationship = relationship; }
    public String getBirthday() { return birthday; }
    public void setBirthday(String birthday) { this.birthday = birthday; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPreferences() { return preferences; }
    public void setPreferences(String preferences) { this.preferences = preferences; }
    public LocalDate getLastContactDate() { return lastContactDate; }
    public void setLastContactDate(LocalDate lastContactDate) { this.lastContactDate = lastContactDate; }
    public Integer getContactIntervalDays() { return contactIntervalDays; }
    public void setContactIntervalDays(Integer contactIntervalDays) { this.contactIntervalDays = contactIntervalDays; }
    public String getGiftNotes() { return giftNotes; }
    public void setGiftNotes(String giftNotes) { this.giftNotes = giftNotes; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
