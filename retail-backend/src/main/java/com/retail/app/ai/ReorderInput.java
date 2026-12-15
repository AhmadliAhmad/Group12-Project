package com.retail.app.ai;

/**
 * Snapshot of one product that the reorder advisor looks at.
 * Built from the database for a branch, or from a test case in the evaluation.
 */
public record ReorderInput(
        Long productId,
        String name,
        int stock,
        int reserved,
        int minStock,
        int sold7,
        int sold30) {

    /** Units that can still be sold: stock minus units reserved by deposits (beh). */
    public int available() {
        return stock - reserved;
    }
}
