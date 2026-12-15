package com.retail.app.ai;

/** A reorder line as shown to the user: the plan item joined with the product's numbers. */
public record ReorderSuggestion(
        Long productId,
        String productName,
        int stock,
        int reserved,
        int available,
        int minStock,
        int sold7,
        int sold30,
        int quantity,
        ReorderPriority priority,
        String reason) {
}
