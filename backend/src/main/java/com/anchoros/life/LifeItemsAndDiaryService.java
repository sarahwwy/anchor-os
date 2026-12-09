package com.anchoros.life;

import com.anchoros.auth.UserContext;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class LifeItemsAndDiaryService {

    private final PersonalItemMapper itemMapper;
    private final LoanRecordMapper loanMapper;
    private final DiaryEntryMapper diaryMapper;

    public LifeItemsAndDiaryService(
            PersonalItemMapper itemMapper,
            LoanRecordMapper loanMapper,
            DiaryEntryMapper diaryMapper
    ) {
        this.itemMapper = itemMapper;
        this.loanMapper = loanMapper;
        this.diaryMapper = diaryMapper;
    }

    public record ItemRequest(
            String name,
            String category,
            Integer quantity,
            String location,
            String status,
            LocalDate purchaseDate,
            BigDecimal price,
            String notes
    ) {}

    public record LoanRequest(
            Long itemId,
            String itemName,
            String direction,
            String counterparty,
            LocalDate loanDate,
            LocalDate dueDate,
            String notes
    ) {}

    public record DiaryRequest(
            LocalDate diaryDate,
            String title,
            String content,
            String mood,
            String weather,
            String imageUrls
    ) {}

    // ==================== 物品清单 ====================

    public List<PersonalItem> listItems(String keyword) {
        Long uid = UserContext.currentUserId();
        LambdaQueryWrapper<PersonalItem> q = new LambdaQueryWrapper<PersonalItem>()
                .eq(PersonalItem::getUserId, uid)
                .orderByDesc(PersonalItem::getId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            q.and(w -> w.like(PersonalItem::getName, kw).or().like(PersonalItem::getLocation, kw));
        }
        return itemMapper.selectList(q);
    }

    @Transactional
    public PersonalItem createItem(ItemRequest req) {
        if (req == null || req.name() == null || req.name().isBlank()) {
            throw new IllegalArgumentException("物品名称不能为空");
        }
        Instant now = Instant.now();
        PersonalItem it = new PersonalItem();
        it.setUserId(UserContext.currentUserId());
        it.setName(req.name().trim());
        it.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim() : "数码");
        it.setQuantity(req.quantity() != null && req.quantity() > 0 ? req.quantity() : 1);
        it.setLocation(req.location() != null ? req.location().trim() : "");
        it.setStatus(normalizeItemStatus(req.status()));
        it.setPurchaseDate(req.purchaseDate());
        it.setPrice(req.price());
        it.setNotes(req.notes() != null ? req.notes().trim() : "");
        it.setCreatedAt(now);
        it.setUpdatedAt(now);
        itemMapper.insert(it);
        return it;
    }

    @Transactional
    public PersonalItem updateItem(Long id, ItemRequest req) {
        PersonalItem it = getOwnedItem(id);
        if (req.name() != null && !req.name().isBlank()) it.setName(req.name().trim());
        if (req.category() != null) it.setCategory(req.category().trim());
        if (req.quantity() != null && req.quantity() > 0) it.setQuantity(req.quantity());
        if (req.location() != null) it.setLocation(req.location().trim());
        if (req.status() != null) it.setStatus(normalizeItemStatus(req.status()));
        if (req.purchaseDate() != null) it.setPurchaseDate(req.purchaseDate());
        if (req.price() != null) it.setPrice(req.price());
        if (req.notes() != null) it.setNotes(req.notes().trim());
        it.setUpdatedAt(Instant.now());
        itemMapper.updateById(it);
        return it;
    }

    @Transactional
    public void deleteItem(Long id) {
        getOwnedItem(id);
        itemMapper.deleteById(id);
    }

    // ==================== 借还记录 ====================

    public List<LoanRecord> listLoans(String statusFilter) {
        Long uid = UserContext.currentUserId();
        LambdaQueryWrapper<LoanRecord> q = new LambdaQueryWrapper<LoanRecord>()
                .eq(LoanRecord::getUserId, uid)
                .orderByAsc(LoanRecord::getStatus) // OUT before RETURNED
                .orderByDesc(LoanRecord::getLoanDate)
                .orderByDesc(LoanRecord::getId);
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            q.eq(LoanRecord::getStatus, statusFilter.toUpperCase(Locale.ROOT));
        }
        return loanMapper.selectList(q);
    }

    @Transactional
    public LoanRecord createLoan(LoanRequest req) {
        Long uid = UserContext.currentUserId();
        if (req == null || req.counterparty() == null || req.counterparty().isBlank()) {
            throw new IllegalArgumentException("请填写借还对象姓名");
        }
        String itemName = req.itemName() != null ? req.itemName().trim() : "";
        if (req.itemId() != null) {
            PersonalItem linked = itemMapper.selectById(req.itemId());
            if (linked != null && uid.equals(linked.getUserId())) {
                if (itemName.isBlank()) itemName = linked.getName();
                if (!"BORROW".equalsIgnoreCase(req.direction())) {
                    linked.setStatus("LENT");
                    linked.setUpdatedAt(Instant.now());
                    itemMapper.updateById(linked);
                }
            }
        }
        if (itemName.isBlank()) {
            throw new IllegalArgumentException("请填写物品名称");
        }
        Instant now = Instant.now();
        LoanRecord lr = new LoanRecord();
        lr.setUserId(uid);
        lr.setItemId(req.itemId());
        lr.setItemName(itemName);
        lr.setDirection("BORROW".equalsIgnoreCase(req.direction()) ? "BORROW" : "LEND");
        lr.setCounterparty(req.counterparty().trim());
        lr.setLoanDate(req.loanDate() != null ? req.loanDate() : LocalDate.now());
        lr.setDueDate(req.dueDate());
        lr.setStatus("OUT");
        lr.setNotes(req.notes() != null ? req.notes().trim() : "");
        lr.setCreatedAt(now);
        lr.setUpdatedAt(now);
        loanMapper.insert(lr);
        return lr;
    }

    @Transactional
    public LoanRecord markReturned(Long id) {
        Long uid = UserContext.currentUserId();
        LoanRecord lr = getOwnedLoan(id);
        Instant now = Instant.now();
        lr.setStatus("RETURNED");
        lr.setReturnDate(LocalDate.now());
        lr.setUpdatedAt(now);
        loanMapper.updateById(lr);

        if (lr.getItemId() != null) {
            PersonalItem linked = itemMapper.selectById(lr.getItemId());
            if (linked != null && uid.equals(linked.getUserId()) && "LENT".equals(linked.getStatus())) {
                linked.setStatus("IN_USE");
                linked.setUpdatedAt(now);
                itemMapper.updateById(linked);
            }
        }
        return lr;
    }

    @Transactional
    public void deleteLoan(Long id) {
        getOwnedLoan(id);
        loanMapper.deleteById(id);
    }

    // ==================== 图文日记 ====================

    public List<DiaryEntry> listDiaries() {
        Long uid = UserContext.currentUserId();
        return diaryMapper.selectList(
                new LambdaQueryWrapper<DiaryEntry>()
                        .eq(DiaryEntry::getUserId, uid)
                        .orderByDesc(DiaryEntry::getDiaryDate)
                        .orderByDesc(DiaryEntry::getId)
        );
    }

    @Transactional
    public DiaryEntry createDiary(DiaryRequest req) {
        if (req == null || req.title() == null || req.title().isBlank() || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException("日记标题和内容不能为空");
        }
        Instant now = Instant.now();
        DiaryEntry d = new DiaryEntry();
        d.setUserId(UserContext.currentUserId());
        d.setDiaryDate(req.diaryDate() != null ? req.diaryDate() : LocalDate.now());
        d.setTitle(req.title().trim());
        d.setContent(req.content().trim());
        d.setMood(req.mood() != null ? req.mood().trim() : "平静");
        d.setWeather(req.weather() != null ? req.weather().trim() : "");
        d.setImageUrls(req.imageUrls() != null ? req.imageUrls().trim() : "");
        d.setCreatedAt(now);
        d.setUpdatedAt(now);
        diaryMapper.insert(d);
        return d;
    }

    @Transactional
    public DiaryEntry updateDiary(Long id, DiaryRequest req) {
        DiaryEntry d = getOwnedDiary(id);
        if (req.diaryDate() != null) d.setDiaryDate(req.diaryDate());
        if (req.title() != null && !req.title().isBlank()) d.setTitle(req.title().trim());
        if (req.content() != null && !req.content().isBlank()) d.setContent(req.content().trim());
        if (req.mood() != null) d.setMood(req.mood().trim());
        if (req.weather() != null) d.setWeather(req.weather().trim());
        if (req.imageUrls() != null) d.setImageUrls(req.imageUrls().trim());
        d.setUpdatedAt(Instant.now());
        diaryMapper.updateById(d);
        return d;
    }

    @Transactional
    public void deleteDiary(Long id) {
        getOwnedDiary(id);
        diaryMapper.deleteById(id);
    }

    private PersonalItem getOwnedItem(Long id) {
        Long uid = UserContext.currentUserId();
        PersonalItem it = itemMapper.selectById(id);
        if (it == null || !uid.equals(it.getUserId())) throw new ResourceNotFoundException("未找到物品: " + id);
        return it;
    }

    private LoanRecord getOwnedLoan(Long id) {
        Long uid = UserContext.currentUserId();
        LoanRecord lr = loanMapper.selectById(id);
        if (lr == null || !uid.equals(lr.getUserId())) throw new ResourceNotFoundException("未找到借还记录: " + id);
        return lr;
    }

    private DiaryEntry getOwnedDiary(Long id) {
        Long uid = UserContext.currentUserId();
        DiaryEntry d = diaryMapper.selectById(id);
        if (d == null || !uid.equals(d.getUserId())) throw new ResourceNotFoundException("未找到日记: " + id);
        return d;
    }

    private static String normalizeItemStatus(String s) {
        if (s == null || s.isBlank()) return "IN_USE";
        String u = s.trim().toUpperCase(Locale.ROOT);
        return Set.of("IN_USE", "IDLE", "LENT", "DISPOSED").contains(u) ? u : "IN_USE";
    }
}
