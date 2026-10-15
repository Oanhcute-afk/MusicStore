package vn.edu.iuh.musicstore.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import vn.edu.iuh.musicstore.ai.AiAssistantService;
import vn.edu.iuh.musicstore.ai.PageAdviceService;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.model.User;
import java.util.UUID;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/ai")
public class AiAssistantController {
    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.ai.PersonalAdviceService personal;
    private final AiAssistantService ai;
    private final CurrentUser current;
    private final PageAdviceService pages;
    private final vn.edu.iuh.musicstore.security.RequestLimits limits;
    private final vn.edu.iuh.musicstore.ai.AiHistoryService history;
    private final vn.edu.iuh.musicstore.ai.AiRequestMetrics metrics;
    public AiAssistantController(AiAssistantService ai, CurrentUser current, PageAdviceService pages, vn.edu.iuh.musicstore.security.RequestLimits limits,
        vn.edu.iuh.musicstore.ai.AiHistoryService history, vn.edu.iuh.musicstore.ai.AiRequestMetrics metrics) {
        this.ai = ai;
        this.current = current;
        this.pages = pages;
        this.limits = limits;
        this.history = history;
        this.metrics = metrics;
    }

    public record Question(String message, Long selectedProductId, String conversationId, Long pageProductId,
        Long pageArticleId) {
        public Question(String message, Long selectedProductId) {
            this(message, selectedProductId, null, null, null);
        }

        public Question(String message, Long selectedProductId, String conversationId) {
            this(message, selectedProductId, conversationId, null, null);
        }
    }

    private record RateWindow(long minute, int count) {}

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("enabled", ai.enabled(), "provider", ai.enabled() ? "google-genai" : "none",
            "message", ai.enabled() ? "Spring AI đang bật" : "Chế độ thống kê, chưa dùng mô hình AI");
    }

    @PostMapping("/chat")
    public Map<String, Object> chat(@RequestBody Question request, HttpServletRequest servletRequest,
    @RequestHeader(value = "X-Guest-Token", required = false) String guestToken,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        return chatInternal(request, servletRequest.getRemoteAddr(), guestToken, consent);
    }

    private static final java.util.concurrent.ThreadPoolExecutor STREAM_POOL = new java.util.concurrent.ThreadPoolExecutor(2,
        4, 30, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.ArrayBlockingQueue<>(8), new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());

    @PostMapping(value = "/chat/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public org.springframework.web.servlet.mvc.method.annotation.SseEmitter stream(@RequestBody Question request,
        HttpServletRequest servletRequest,
    @RequestHeader(value = "X-Guest-Token", required = false) String guestToken, @RequestHeader(value = "X-Analytics-Consent",
        required = false) String consent) {
        var emitter = new org.springframework.web.servlet.mvc.method.annotation.SseEmitter(120000L);
        String ip = servletRequest.getRemoteAddr();
        var closed = new java.util.concurrent.atomic.AtomicBoolean(false);
        java.util.function.BiConsumer<String, Object> send = (kind, data) -> {
            if (closed.get())
                return;
            try {
                emitter.send(org.springframework.web.servlet.mvc.method.annotation.SseEmitter.event().name(kind).data(data,
                    org.springframework.http.MediaType.APPLICATION_JSON));
            } catch (java.io.IOException | IllegalStateException e) {
                closed.set(true);
            }
        };
        try {
            var task = STREAM_POOL.submit(new org.springframework.security.concurrent.DelegatingSecurityContextRunnable(() -> {
                vn.edu.iuh.musicstore.ai.AiStreamEvents.bind(send);
                try {
                    send.accept("progress", "Đang tiếp nhận câu hỏi…");
                    var answer = chatInternal(request, ip, guestToken, consent);
                    send.accept("result", answer);
                } catch (org.springframework.web.server.ResponseStatusException ex) {
                    send.accept("failure", java.util.Map.of("message", java.util.Objects.toString(ex.getReason(),
                        "Không thể xử lý")));
                } catch (Exception ex) {
                    send.accept("failure", java.util.Map.of("message", "Không thể xử lý câu hỏi. Vui lòng thử lại."));
                } finally {
                    vn.edu.iuh.musicstore.ai.AiStreamEvents.clear();
                    emitter.complete();
                }
            }));
            emitter.onTimeout(() -> {
                closed.set(true);
                task.cancel(true);
                emitter.complete();
            });
            emitter.onError(e -> {
                closed.set(true);
                task.cancel(true);
            });
            emitter.onCompletion(() -> closed.set(true));
        } catch (java.util.concurrent.RejectedExecutionException ex) {
            send.accept("failure", java.util.Map.of("message", "AI đang bận, vui lòng thử lại"));
            emitter.complete();
        }
        return emitter;
    }

    private Map<String, Object> chatInternal(Question request, String ip, String guestToken, String consent) {
        User user = current.optional();
        if (!limits.allow("ai-chat-ip:" + ip, 10, 60) || user != null && !limits.allow("ai-chat-user:" + user.getId(),
            10, 60))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Tối đa 10 câu hỏi mỗi phút");
        String privateConversation = request == null || request.conversationId() == null ? null : vn.edu.iuh.musicstore.ai.AiHistoryService.uuid(request.conversationId());
        var privateAnswer = personal.answerTurn(request == null ? null : request.message(), user, privateConversation,
            request != null && ai.isResetRequest(request.message()));
        if (privateAnswer != null)
            return privateAnswer;
        // No Gemini prompt, shared memory or saved history.
        String conversationId;
        if (user != null) {
            conversationId = "account:" + user.getId();
        } else {
            try {
                conversationId = "guest:" + UUID.fromString(guestToken);
            } catch (RuntimeException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thiếu mã phiên khách hợp lệ");
            }
        }
        if (request != null && request.conversationId() != null) {
            try {
                conversationId += ":" + UUID.fromString(request.conversationId()).toString();
            } catch (RuntimeException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mã hội thoại không hợp lệ");
            }
        }
        boolean page = request != null && (request.pageProductId() != null || request.pageArticleId() != null);
        String historyId = request == null || request.conversationId() == null ? null : UUID.fromString(request.conversationId())
            .toString();
        boolean saved = user != null && "CUSTOMER".equals(user.getRole()) && historyId != null && history.exists(user.getId(),
            historyId);
        if (saved && (page ? pages.needsHistory(conversationId, request.pageProductId(), request.pageArticleId()) : ai.needsHistory(conversationId))) {
            var turns = history.recentTurns(user.getId(), historyId, request.pageProductId(), request.pageArticleId());
            if (page)
                pages.restoreHistory(conversationId, request.pageProductId(), request.pageArticleId(), turns);
            else
                ai.restoreHistory(conversationId, turns);
        }
        var trace = vn.edu.iuh.musicstore.ai.AiRequestTrace.begin();
        boolean success = false;
        try {
            if (page)
                vn.edu.iuh.musicstore.ai.AiRequestTrace.catalog();
            var answer = page ? pages.answer(request.message(), conversationId, request.pageProductId(), request.pageArticleId()) : ai.answer(request == null
                ? null : request.message(), conversationId, guestToken, "true".equalsIgnoreCase(consent), request == null
                ? null : request.selectedProductId());
            if (Boolean.TRUE.equals(answer.get("cached")))
                vn.edu.iuh.musicstore.ai.AiRequestTrace.cached();
            if (!page && !trace.usedMemory() && !ai.isResetRequest(request.message()))
                ai.rememberLocalTurn(conversationId, request.message(), String.valueOf(answer.get("reply")));
            var enriched = new java.util.LinkedHashMap<String, Object>(answer);
            enriched.put("sources", trace.sources());
            if (saved)
                history.append(user.getId(), historyId, request.message(), request.pageProductId(), request.pageArticleId(),
                    enriched);
            success = true;
            return enriched;
        } finally {
            metrics.record(trace, success);
            trace.close();
        }
    }
}
