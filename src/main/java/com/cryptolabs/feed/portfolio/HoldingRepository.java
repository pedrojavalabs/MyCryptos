package com.cryptolabs.feed.portfolio;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HoldingRepository extends JpaRepository<Holding, Long> {

    List<Holding> findByUserIdOrderByAsset(Long userId);

    Optional<Holding> findByUserIdAndAsset(Long userId, String asset);

    long deleteByUserIdAndAsset(Long userId, String asset);
}
