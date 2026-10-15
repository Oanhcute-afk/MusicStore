package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.CustomerNotificationService;

@RestController
@RequestMapping("/api/notifications")
public class CustomerNotificationController {
    private final CustomerNotificationService notifications;
    public CustomerNotificationController(CustomerNotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/summary")
    public Object summary() {
        return notifications.summary();
    }

    @PostMapping("/read-all")
    public void all() {
        notifications.markAll();
    }

    @GetMapping("/page")
    public Object page(@RequestParam(defaultValue = "ALL") String type, @RequestParam(defaultValue = "false") boolean unread,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return notifications.page(type, unread, page, size);
    }

    @GetMapping
    public Object mine() {
        return notifications.mine();
    }

    @PutMapping("/{id}/read")
    public void markRead(@PathVariable Long id) {
        notifications.markRead(id);
    }
}
