package com.sugarfit.template.repository;

import com.sugarfit.template.entity.ExampleRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ExampleRequestRepository extends JpaRepository<ExampleRequestEntity, UUID> {

    // Named parameter (:userId) is bound by the JDBC driver — safe against SQL injection
    @Query("SELECT e FROM ExampleRequestEntity e WHERE e.userId = :userId ORDER BY e.createdAt DESC")
    List<ExampleRequestEntity> findRequestsByUserId(@Param("userId") String userId);
}
