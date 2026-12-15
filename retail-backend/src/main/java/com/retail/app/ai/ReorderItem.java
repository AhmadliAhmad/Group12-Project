package com.retail.app.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** One line of the reorder plan returned by the model (or by the rule-based fallback). */
public record ReorderItem(
        @JsonPropertyDescription("productId of the product to reorder, copied exactly from the input")
        Long productId,
        @JsonPropertyDescription("Number of units to order, a positive whole number")
        Integer quantity,
        @JsonPropertyDescription("HIGH if the product runs out within 7 days or is at/below minimum stock, MEDIUM within 14 days, LOW otherwise")
        ReorderPriority priority,
        @JsonPropertyDescription("One short sentence in Azerbaijani explaining why, citing the numbers")
        String reason) {
}
