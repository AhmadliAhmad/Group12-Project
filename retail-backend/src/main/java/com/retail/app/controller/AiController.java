package com.retail.app.controller;

import com.retail.app.ai.AiReorderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiReorderService aiReorderService;

    // URL: GET /api/ai/reorder-suggestions?storeId=1
    @GetMapping("/reorder-suggestions")
    public ResponseEntity<?> reorderSuggestions(@RequestParam(required = false) Long storeId) {
        try {
            return ResponseEntity.ok(aiReorderService.suggest(storeId));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    // URL: GET /api/ai/status  (AI qoşulubmu?)
    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of("aiEnabled", aiReorderService.aiEnabled());
    }
}
