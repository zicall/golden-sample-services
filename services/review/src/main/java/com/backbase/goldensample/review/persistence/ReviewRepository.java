package com.backbase.goldensample.review.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface ReviewRepository extends JpaRepository<ReviewEntity, Long> {

    @Transactional(readOnly = true)
    List<ReviewEntity> findByProductId(long productId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("DELETE FROM ReviewEntity r WHERE r.productId = :productId")
    void deleteByProductId(@Param("productId") long productId);
}
