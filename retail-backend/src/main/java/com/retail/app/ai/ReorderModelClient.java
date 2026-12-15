package com.retail.app.ai;

import java.util.List;

/** Asks a model for a reorder plan. Implemented by {@link ClaudeReorderClient}; replaced by fakes in tests. */
public interface ReorderModelClient {

    /** Model id, shown in the result. */
    String model();

    /** @throws ReorderModelException when no usable answer comes back */
    ReorderPlan suggest(List<ReorderInput> inputs);
}
