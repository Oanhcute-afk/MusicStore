package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.*;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ComplaintCaseController {
    private final ComplaintCaseService cases;
    public ComplaintCaseController(ComplaintCaseService cases) {
        this.cases = cases;
    }

    @GetMapping("/orders/{id}/cases")
    public Object mine(@PathVariable Long id) {
        return cases.mine(id);
    }

    @GetMapping("/orders/{id}/cases/blocked-items")
    public Object blockedItems(@PathVariable Long id) {
        return cases.blockedItemsForOrder(id);
    }

    @PostMapping(value = "/orders/{id}/cases", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Object create(@PathVariable Long id, @RequestParam String kind, @RequestParam String reason, @RequestParam Long itemId,
    @RequestParam(defaultValue = "1") int quantity, @RequestParam(required = false) List<MultipartFile> image,
    @RequestParam(required = false) Long serialId) {
        if (image != null && image.size() > 3)
            throw ErrorUtil.bad("Tối đa 3 ảnh");
        var photos = new ArrayList<byte[]>();
        if (image != null)
            for (var file : image)
                if (!file.isEmpty())
                    photos.add(ReviewPhoto.decode(file));
        return cases.create(id, kind, reason, itemId, quantity, photos, serialId);
    }

    @GetMapping("/staff/cases/page")
    public Object page(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "OPEN") String status,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return cases.page(q, status, page, size);
    }

    @GetMapping("/staff/cases")
    public Object all() {
        return cases.all();
    }

    @GetMapping("/cases/{id}")
    public Object detail(@PathVariable Long id) {
        return cases.detail(id);
    }

    @GetMapping("/cases/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable Long id, @RequestParam(required = false) Long imageId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG).header("X-Content-Type-Options",
            "nosniff").body(cases.image(id, imageId));
    }

    public record Message(String note) {}

    @PostMapping("/cases/{id}/messages")
    public Object message(@PathVariable Long id, @RequestBody Message request) {
        return cases.message(id, request.note());
    }

    public record Action(String action, String note, String decision, Long itemId, Integer quantity, Integer verifiedWarrantyMonths,
        boolean sellable, boolean physicalDone) {}

    @PostMapping("/staff/cases/{id}/action")
    public Object action(@PathVariable Long id, @RequestBody Action request) {
        return cases.act(id, request.action(), request.note(), request.decision(), request.itemId(), request.quantity(),
            request.verifiedWarrantyMonths(), request.sellable(), request.physicalDone());
    }

    public record BlockRequest(String reason) {}

    @PostMapping("/staff/cases/{id}/block-customer")
    public Object blockCustomer(@PathVariable Long id, @RequestBody BlockRequest request) {
        return cases.blockCustomerForItem(id, request == null ? null : request.reason());
    }

    @PostMapping("/staff/cases/{id}/unblock-customer")
    public Object unblockCustomer(@PathVariable Long id, @RequestBody BlockRequest request) {
        return cases.unblockCustomerForItem(id, request == null ? null : request.reason());
    }
}
