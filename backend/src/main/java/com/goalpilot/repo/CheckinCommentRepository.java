package com.goalpilot.repo;

import com.goalpilot.domain.CheckinComment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckinCommentRepository extends JpaRepository<CheckinComment, UUID> {
    List<CheckinComment> findByAchievementIdOrderByCreatedAt(UUID achievementId);
}
