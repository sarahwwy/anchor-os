package com.anchoros.life;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/life")
public class LifeArchiveController {

    private final LifeArchiveService archiveService;

    public LifeArchiveController(LifeArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    public record SaveDocumentRequest(
            @Size(max = 24) String docType,
            @NotBlank(message = "证件/合同名称不能为空") @Size(max = 120) String title,
            @Size(max = 80) String docNumber,
            @Size(max = 120) String issuer,
            LocalDate issueDate,
            LocalDate expiryDate,
            Integer remindDaysBefore,
            @Size(max = 2000) String attachmentUrls,
            @Size(max = 1000) String notes
    ) {}

    public record SavePersonRequest(
            @NotBlank(message = "姓名不能为空") @Size(max = 80) String name,
            @Size(max = 24) String relationship,
            @Size(max = 16) String birthday,
            @Size(max = 40) String phone,
            @Size(max = 500) String preferences,
            LocalDate lastContactDate,
            Integer contactIntervalDays,
            @Size(max = 500) String giftNotes,
            @Size(max = 1000) String notes
    ) {}

    // ==================== 证件 / 合同 / 保单 ====================

    @GetMapping("/documents")
    public ApiResponse<List<PersonalDocument>> listDocuments() {
        return ApiResponse.ok(archiveService.listDocuments());
    }

    @PostMapping("/documents")
    public ApiResponse<PersonalDocument> createDocument(@Valid @RequestBody SaveDocumentRequest req) {
        return ApiResponse.ok(archiveService.createDocument(
                req.docType(), req.title(), req.docNumber(), req.issuer(),
                req.issueDate(), req.expiryDate(), req.remindDaysBefore(),
                req.attachmentUrls(), req.notes()
        ));
    }

    @PutMapping("/documents/{id}")
    public ApiResponse<PersonalDocument> updateDocument(
            @PathVariable Long id,
            @Valid @RequestBody SaveDocumentRequest req
    ) {
        return ApiResponse.ok(archiveService.updateDocument(
                id, req.docType(), req.title(), req.docNumber(), req.issuer(),
                req.issueDate(), req.expiryDate(), req.remindDaysBefore(),
                req.attachmentUrls(), req.notes()
        ));
    }

    @DeleteMapping("/documents/{id}")
    public ApiResponse<Void> deleteDocument(@PathVariable Long id) {
        archiveService.deleteDocument(id);
        return ApiResponse.ok();
    }

    // ==================== 重要人脉与亲友备忘 ====================

    @GetMapping("/people")
    public ApiResponse<List<ImportantPerson>> listPeople() {
        return ApiResponse.ok(archiveService.listPeople());
    }

    @PostMapping("/people")
    public ApiResponse<ImportantPerson> createPerson(@Valid @RequestBody SavePersonRequest req) {
        return ApiResponse.ok(archiveService.createPerson(
                req.name(), req.relationship(), req.birthday(), req.phone(),
                req.preferences(), req.lastContactDate(), req.contactIntervalDays(),
                req.giftNotes(), req.notes()
        ));
    }

    @PutMapping("/people/{id}")
    public ApiResponse<ImportantPerson> updatePerson(
            @PathVariable Long id,
            @Valid @RequestBody SavePersonRequest req
    ) {
        return ApiResponse.ok(archiveService.updatePerson(
                id, req.name(), req.relationship(), req.birthday(), req.phone(),
                req.preferences(), req.lastContactDate(), req.contactIntervalDays(),
                req.giftNotes(), req.notes()
        ));
    }

    @PostMapping("/people/{id}/contacted")
    public ApiResponse<ImportantPerson> markContacted(@PathVariable Long id) {
        return ApiResponse.ok(archiveService.markContactedToday(id));
    }

    @DeleteMapping("/people/{id}")
    public ApiResponse<Void> deletePerson(@PathVariable Long id) {
        archiveService.deletePerson(id);
        return ApiResponse.ok();
    }
}
