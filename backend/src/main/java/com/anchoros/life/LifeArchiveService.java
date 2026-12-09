package com.anchoros.life;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * 生活档案管理服务：证件/合同/保单到期管家 + 重要人脉备忘。
 */
@Service
public class LifeArchiveService {

    private final PersonalDocumentMapper documentMapper;
    private final ImportantPersonMapper personMapper;

    public LifeArchiveService(PersonalDocumentMapper documentMapper, ImportantPersonMapper personMapper) {
        this.documentMapper = documentMapper;
        this.personMapper = personMapper;
    }

    // ==================== 证件 / 合同 / 保单 ====================

    @Transactional(readOnly = true)
    public List<PersonalDocument> listDocuments() {
        List<PersonalDocument> list = documentMapper.selectList(
                new LambdaQueryWrapper<PersonalDocument>().orderByDesc(PersonalDocument::getId)
        );
        list.sort(Comparator.comparing(
                PersonalDocument::getExpiryDate,
                Comparator.nullsLast(Comparator.naturalOrder())
        ));
        return list;
    }

    @Transactional
    public PersonalDocument createDocument(
            String docType,
            String title,
            String docNumber,
            String issuer,
            LocalDate issueDate,
            LocalDate expiryDate,
            Integer remindDaysBefore,
            String attachmentUrls,
            String notes
    ) {
        PersonalDocument d = new PersonalDocument();
        d.setDocType(docType != null && !docType.isBlank() ? docType.trim().toUpperCase() : "ID_CARD");
        d.setTitle(title.trim());
        d.setDocNumber(trimOrNull(docNumber));
        d.setIssuer(trimOrNull(issuer));
        d.setIssueDate(issueDate);
        d.setExpiryDate(expiryDate);
        d.setRemindDaysBefore(remindDaysBefore != null && remindDaysBefore > 0 ? remindDaysBefore : 60);
        d.setAttachmentUrls(trimOrNull(attachmentUrls));
        d.setNotes(trimOrNull(notes));
        Instant now = Instant.now();
        d.setCreatedAt(now);
        d.setUpdatedAt(now);
        documentMapper.insert(d);
        return d;
    }

    @Transactional
    public PersonalDocument updateDocument(
            Long id,
            String docType,
            String title,
            String docNumber,
            String issuer,
            LocalDate issueDate,
            LocalDate expiryDate,
            Integer remindDaysBefore,
            String attachmentUrls,
            String notes
    ) {
        PersonalDocument d = documentMapper.selectById(id);
        if (d == null) {
            throw new ResourceNotFoundException("未找到证件或保单档案: " + id);
        }
        if (docType != null && !docType.isBlank()) d.setDocType(docType.trim().toUpperCase());
        if (title != null && !title.isBlank()) d.setTitle(title.trim());
        d.setDocNumber(trimOrNull(docNumber));
        d.setIssuer(trimOrNull(issuer));
        d.setIssueDate(issueDate);
        d.setExpiryDate(expiryDate);
        if (remindDaysBefore != null && remindDaysBefore > 0) d.setRemindDaysBefore(remindDaysBefore);
        d.setAttachmentUrls(trimOrNull(attachmentUrls));
        d.setNotes(trimOrNull(notes));
        d.setUpdatedAt(Instant.now());
        documentMapper.updateById(d);
        return d;
    }

    @Transactional
    public void deleteDocument(Long id) {
        if (documentMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到证件或保单档案: " + id);
        }
    }

    // ==================== 重要人脉与亲友备忘 ====================

    @Transactional(readOnly = true)
    public List<ImportantPerson> listPeople() {
        return personMapper.selectList(
                new LambdaQueryWrapper<ImportantPerson>().orderByDesc(ImportantPerson::getId)
        );
    }

    @Transactional
    public ImportantPerson createPerson(
            String name,
            String relationship,
            String birthday,
            String phone,
            String preferences,
            LocalDate lastContactDate,
            Integer contactIntervalDays,
            String giftNotes,
            String notes
    ) {
        ImportantPerson p = new ImportantPerson();
        p.setName(name.trim());
        p.setRelationship(relationship != null && !relationship.isBlank() ? relationship.trim().toUpperCase() : "FRIEND");
        p.setBirthday(trimOrNull(birthday));
        p.setPhone(trimOrNull(phone));
        p.setPreferences(trimOrNull(preferences));
        p.setLastContactDate(lastContactDate);
        p.setContactIntervalDays(contactIntervalDays != null && contactIntervalDays > 0 ? contactIntervalDays : null);
        p.setGiftNotes(trimOrNull(giftNotes));
        p.setNotes(trimOrNull(notes));
        Instant now = Instant.now();
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        personMapper.insert(p);
        return p;
    }

    @Transactional
    public ImportantPerson updatePerson(
            Long id,
            String name,
            String relationship,
            String birthday,
            String phone,
            String preferences,
            LocalDate lastContactDate,
            Integer contactIntervalDays,
            String giftNotes,
            String notes
    ) {
        ImportantPerson p = personMapper.selectById(id);
        if (p == null) {
            throw new ResourceNotFoundException("未找到人脉档案: " + id);
        }
        if (name != null && !name.isBlank()) p.setName(name.trim());
        if (relationship != null && !relationship.isBlank()) p.setRelationship(relationship.trim().toUpperCase());
        p.setBirthday(trimOrNull(birthday));
        p.setPhone(trimOrNull(phone));
        p.setPreferences(trimOrNull(preferences));
        p.setLastContactDate(lastContactDate);
        p.setContactIntervalDays(contactIntervalDays != null && contactIntervalDays > 0 ? contactIntervalDays : null);
        p.setGiftNotes(trimOrNull(giftNotes));
        p.setNotes(trimOrNull(notes));
        p.setUpdatedAt(Instant.now());
        personMapper.updateById(p);
        return p;
    }

    @Transactional
    public ImportantPerson markContactedToday(Long id) {
        ImportantPerson p = personMapper.selectById(id);
        if (p == null) {
            throw new ResourceNotFoundException("未找到人脉档案: " + id);
        }
        p.setLastContactDate(LocalDate.now());
        p.setUpdatedAt(Instant.now());
        personMapper.updateById(p);
        return p;
    }

    @Transactional
    public void deletePerson(Long id) {
        if (personMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到人脉档案: " + id);
        }
    }

    /**
     * 解析生日字符串（支持 MM-DD 或 YYYY-MM-DD），返回距离下一次生日的日期，无效返回 null。
     */
    public static LocalDate nextBirthdayDate(String birthday, LocalDate today) {
        if (birthday == null || birthday.isBlank()) return null;
        String b = birthday.trim();
        try {
            MonthDay md;
            if (b.matches("\\d{4}-\\d{2}-\\d{2}")) {
                LocalDate full = LocalDate.parse(b);
                md = MonthDay.of(full.getMonth(), full.getDayOfMonth());
            } else if (b.matches("\\d{2}-\\d{2}")) {
                String[] parts = b.split("-");
                md = MonthDay.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
            } else {
                return null;
            }
            LocalDate candidate = md.atYear(today.getYear());
            if (candidate.isBefore(today)) {
                candidate = md.atYear(today.getYear() + 1);
            }
            return candidate;
        } catch (Exception e) {
            return null;
        }
    }

    public static Long daysUntilBirthday(String birthday, LocalDate today) {
        LocalDate next = nextBirthdayDate(birthday, today);
        return next == null ? null : ChronoUnit.DAYS.between(today, next);
    }

    private String trimOrNull(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim();
    }
}
