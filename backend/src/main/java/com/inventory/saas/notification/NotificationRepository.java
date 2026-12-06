package com.inventory.saas.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    @Query("SELECT n FROM Notification n WHERE n.company.id = :companyId AND (:userId IS NULL OR n.user.id = :userId OR n.user IS NULL) ORDER BY n.createdAt DESC")
    Page<Notification> findByCompanyAndUser(@Param("companyId") UUID companyId, @Param("userId") UUID userId, Pageable pageable);

    @Query("SELECT COUNT(n) FROM Notification n WHERE n.company.id = :companyId AND (:userId IS NULL OR n.user.id = :userId OR n.user IS NULL) AND n.read = false")
    long countUnread(@Param("companyId") UUID companyId, @Param("userId") UUID userId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.company.id = :companyId AND (:userId IS NULL OR n.user.id = :userId OR n.user IS NULL)")
    void markAllAsRead(@Param("companyId") UUID companyId, @Param("userId") UUID userId);
}

