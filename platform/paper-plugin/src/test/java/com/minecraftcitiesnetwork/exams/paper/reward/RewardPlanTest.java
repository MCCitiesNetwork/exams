package com.minecraftcitiesnetwork.exams.paper.reward;

import com.minecraftcitiesnetwork.exams.core.exam.Rewards;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class RewardPlanTest {

    @Test
    void emptyRewardsStillGrantTheExamNode() {
        RewardPlan plan = RewardPlan.of("driver", Rewards.EMPTY);
        Assertions.assertEquals(List.of("exams.exam.driver"), plan.permissions());
        Assertions.assertEquals(List.of(), plan.addGroups());
        Assertions.assertEquals(List.of(), plan.removeGroups());
        Assertions.assertEquals(List.of(), plan.clearTracks());
    }

    @Test
    void groupsAreLowerCasedBecauseLuckPermsStoresThemSo() {
        RewardPlan plan = RewardPlan.of("driver",
                new Rewards(List.of("Citizen"), List.of("Immigrant"), List.of("professions"), List.of()));
        Assertions.assertEquals(List.of("citizen"), plan.addGroups());
        Assertions.assertEquals(List.of("immigrant"), plan.removeGroups());
        Assertions.assertEquals(List.of("professions"), plan.clearTracks());
    }

    @Test
    void theExamNodeComesAfterTheExamsOwnPermissionsAndIsNotDuplicated() {
        RewardPlan plan = RewardPlan.of("driver",
                new Rewards(List.of(), List.of(), List.of(), List.of("essentials.fly", "exams.exam.driver")));
        Assertions.assertEquals(List.of("essentials.fly", "exams.exam.driver"), plan.permissions());
    }

    @Test
    void aGroupBothAddedAndRemovedEndsUpAdded() {
        RewardPlan plan = RewardPlan.of("driver",
                new Rewards(List.of("citizen"), List.of("CITIZEN", "immigrant"), List.of(), List.of()));
        Assertions.assertEquals(List.of("immigrant"), plan.removeGroups());
        Assertions.assertEquals(List.of("citizen"), plan.addGroups());
    }
}
