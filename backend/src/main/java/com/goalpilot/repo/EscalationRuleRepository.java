package com.goalpilot.repo;

import com.goalpilot.domain.EscalationRule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EscalationRuleRepository extends JpaRepository<EscalationRule, UUID> {
    List<EscalationRule> findByActiveTrue();
    Optional<EscalationRule> findByRuleType(String ruleType);
}
