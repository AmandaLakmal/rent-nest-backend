package com.rentnest.rentnest.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/** "Staff" in spec section 9. Each service still limits the records with {@link PropertyScope}. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@PreAuthorize("hasAnyRole('COMPANY_ADMIN', 'PROPERTY_MANAGER', 'LANDLORD')")
public @interface StaffOnly {
}
