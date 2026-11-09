package com.example.metame_backend.domain.counseling.domain.router;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class ModelRouterTest {

    @Test
    void complexityIsTheWeightedSumOfTheFiveFeatures() {
        var f = new ModelRouter.Features(1, 0, 0, 0, 0);
        assertThat(ModelRouter.complexity(f, ModelRouter.DEFAULT_WEIGHTS))
                .isCloseTo(ModelRouter.DEFAULT_WEIGHTS.ambiguity(), within(1e-9));
    }

    @Test
    void requiredTierFollowsTheScoreBands() {
        assertThat(ModelRouter.requiredTier(0.10)).isEqualTo(ModelTier.LOCAL);
        assertThat(ModelRouter.requiredTier(0.40)).isEqualTo(ModelTier.HAIKU);
        assertThat(ModelRouter.requiredTier(0.60)).isEqualTo(ModelTier.SONNET);
        assertThat(ModelRouter.requiredTier(0.90)).isEqualTo(ModelTier.MULTI_AGENT_SONNET);
    }

    @Test
    void freePlanNeverGetsSonnetEvenWhenTheRequestIsComplex() {
        assertThat(ModelRouter.actualTier(ModelTier.MULTI_AGENT_SONNET, Plan.FREE, ModelTier.MULTI_AGENT_SONNET))
                .isEqualTo(ModelTier.HAIKU);
    }

    @Test
    void remainingBudgetCapsTheTierBelowThePlan() {
        assertThat(ModelRouter.actualTier(ModelTier.SONNET, Plan.SUPER, ModelTier.HAIKU)).isEqualTo(ModelTier.HAIKU);
    }

    @Test
    void actualTierIsNeverAboveTheRequiredTier() {
        assertThat(ModelRouter.actualTier(ModelTier.LOCAL, Plan.SUPER, ModelTier.MULTI_AGENT_SONNET))
                .isEqualTo(ModelTier.LOCAL);
    }
}
