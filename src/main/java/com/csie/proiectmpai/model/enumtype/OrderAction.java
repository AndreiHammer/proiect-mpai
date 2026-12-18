package com.csie.proiectmpai.model.enumtype;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Set;

@Getter
@RequiredArgsConstructor
public enum OrderAction {
    PAY("Mark as Paid", Set.of(UserRole.CUSTOMER, UserRole.ADMIN)),
    SHIP("Ship Order", Set.of(UserRole.ADMIN)),
    DELIVER("Mark as Delivered", Set.of(UserRole.ADMIN)),
    CANCEL("Cancel Order", Set.of(UserRole.CUSTOMER, UserRole.ADMIN));

    private final String displayName;
    private final Set<UserRole> allowedRoles;

    public boolean isAllowedFor(UserRole role) {
        return role != null && allowedRoles.contains(role);
    }
}