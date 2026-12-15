package com.retail.app.ai;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/** Structured output schema: the list of products that should be reordered. */
public record ReorderPlan(
        @JsonPropertyDescription("Only products that need to be reordered now; empty if none")
        List<ReorderItem> items) {
}
