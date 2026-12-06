package com.inventory.saas.notification;

import com.inventory.saas.common.PageResponse;
import com.inventory.saas.common.TenantContext;
import com.inventory.saas.exception.ResourceNotFoundException;
import com.inventory.saas.notification.dto.NotificationDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional(readOnly = true)
    public PageResponse<NotificationDto> getNotifications(Pageable pageable) {
        UUID companyId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        Page<Notification> page = notificationRepository.findByCompanyAndUser(companyId, userId, pageable);
        List<NotificationDto> dtos = page.getContent().stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return PageResponse.of(page, dtos);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount() {
        UUID companyId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        return notificationRepository.countUnread(companyId, userId);
    }

    @Transactional
    public void markAllAsRead() {
        UUID companyId = TenantContext.getTenantId();
        UUID userId = TenantContext.getUserId();
        notificationRepository.markAllAsRead(companyId, userId);
    }

    @Transactional
    public void markAsRead(UUID id) {
        Notification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    private NotificationDto mapToDto(Notification n) {
        return NotificationDto.builder()
                .id(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .type(n.getType())
                .read(n.getRead())
                .referenceId(n.getReferenceId())
                .createdAt(n.getCreatedAt())
                .build();
    }
}

