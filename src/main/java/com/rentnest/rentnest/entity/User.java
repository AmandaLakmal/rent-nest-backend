package com.rentnest.rentnest.entity;

import com.rentnest.rentnest.entity.enums.Role;
import com.rentnest.rentnest.entity.enums.UserStatus;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends CompanyEntity {
    private String fullName;
    private String email;
    private String phone;

    /** Empty until the invite is accepted. */
    @Setter(AccessLevel.NONE)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    private boolean active = true;

    /** Goes up when the password changes, which ends every older session. */
    @Setter(AccessLevel.NONE)
    private int sessionVersion;

    public User(Long companyId, String fullName, String email, String phone, Role role) {
        super(companyId);
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.role = role;
    }

    public void changePassword(String newHash) {
        passwordHash = newHash;
        sessionVersion++;
    }

    public UserStatus getStatus() {
        if (!active) {
            return UserStatus.INACTIVE;
        }
        return passwordHash == null ? UserStatus.INVITED : UserStatus.ACTIVE;
    }
}
