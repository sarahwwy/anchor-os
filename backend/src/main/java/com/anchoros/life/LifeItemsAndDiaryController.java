package com.anchoros.life;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/life")
public class LifeItemsAndDiaryController {

    private final LifeItemsAndDiaryService service;

    public LifeItemsAndDiaryController(LifeItemsAndDiaryService service) {
        this.service = service;
    }

    @GetMapping("/items")
    public ApiResponse<List<PersonalItem>> listItems(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listItems(keyword));
    }

    @PostMapping("/items")
    public ApiResponse<PersonalItem> createItem(@RequestBody LifeItemsAndDiaryService.ItemRequest req) {
        return ApiResponse.ok(service.createItem(req));
    }

    @PutMapping("/items/{id}")
    public ApiResponse<PersonalItem> updateItem(
            @PathVariable Long id,
            @RequestBody LifeItemsAndDiaryService.ItemRequest req
    ) {
        return ApiResponse.ok(service.updateItem(id, req));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<Void> deleteItem(@PathVariable Long id) {
        service.deleteItem(id);
        return ApiResponse.ok();
    }

    @GetMapping("/loans")
    public ApiResponse<List<LoanRecord>> listLoans(@RequestParam(defaultValue = "ALL") String status) {
        return ApiResponse.ok(service.listLoans(status));
    }

    @PostMapping("/loans")
    public ApiResponse<LoanRecord> createLoan(@RequestBody LifeItemsAndDiaryService.LoanRequest req) {
        return ApiResponse.ok(service.createLoan(req));
    }

    @PostMapping("/loans/{id}/return")
    public ApiResponse<LoanRecord> returnLoan(@PathVariable Long id) {
        return ApiResponse.ok(service.markReturned(id));
    }

    @DeleteMapping("/loans/{id}")
    public ApiResponse<Void> deleteLoan(@PathVariable Long id) {
        service.deleteLoan(id);
        return ApiResponse.ok();
    }

    @GetMapping("/diaries")
    public ApiResponse<List<DiaryEntry>> listDiaries() {
        return ApiResponse.ok(service.listDiaries());
    }

    @PostMapping("/diaries")
    public ApiResponse<DiaryEntry> createDiary(@RequestBody LifeItemsAndDiaryService.DiaryRequest req) {
        return ApiResponse.ok(service.createDiary(req));
    }

    @PutMapping("/diaries/{id}")
    public ApiResponse<DiaryEntry> updateDiary(
            @PathVariable Long id,
            @RequestBody LifeItemsAndDiaryService.DiaryRequest req
    ) {
        return ApiResponse.ok(service.updateDiary(id, req));
    }

    @DeleteMapping("/diaries/{id}")
    public ApiResponse<Void> deleteDiary(@PathVariable Long id) {
        service.deleteDiary(id);
        return ApiResponse.ok();
    }
}
