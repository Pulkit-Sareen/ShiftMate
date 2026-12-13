package com.shiftmate.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "admins")
public class Admin extends User {

    public Admin() {
        super(Role.ADMIN);
    }

    @Override
    public String displayName() {
        return getName();
    }
}
