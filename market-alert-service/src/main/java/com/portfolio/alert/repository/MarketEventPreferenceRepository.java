package com.portfolio.alert.repository;

import com.portfolio.alert.entity.MarketEventPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MarketEventPreferenceRepository extends JpaRepository<MarketEventPreference, Long> {

    Optional<MarketEventPreference> findByUserId(String userId);

    @Query("SELECT DISTINCT p.userId FROM MarketEventPreference p")
    List<String> findDistinctUserIds();
}
