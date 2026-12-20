package com.goalpilot.repo;

import com.goalpilot.domain.Profile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

    Optional<Profile> findByEmailIgnoreCase(String email);

    List<Profile> findByRole(com.goalpilot.domain.UserRole role);

    List<Profile> findByManagerId(UUID managerId);

    @Query("select p from Profile p left join fetch p.manager order by p.fullName")
    List<Profile> findAllWithManager();

    @Query("select p from Profile p left join fetch p.manager where p.id = :id")
    Optional<Profile> findByIdWithManager(@Param("id") UUID id);
}
