package com.enterprise.procurement.request.interfaces.dto.response;

import com.enterprise.procurement.request.domain.enums.SupplementRequestStatus;

public record SupplementRequestStatusResult(Long id, SupplementRequestStatus status) {
}
