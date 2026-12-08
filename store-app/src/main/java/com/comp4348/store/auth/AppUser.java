package com.comp4348.store.auth;

import jakarta.persistence.*;

// Owner: Member A
@Entity
@Table(name = "app_user")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String email;

    @Column(length = 100)
    private String bankAccountId;

    @Column(length = 255)
    private String fullName;

    @Column(nullable = false)
    private boolean catalogAdmin;

    public boolean isCatalogAdmin() { return catalogAdmin; }

    protected AppUser() {
    }

    public AppUser(String username, String passwordHash, String email) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getEmail() {
        return email;
    }

    public String getBankAccountId() { return bankAccountId; }

    public String getFullName() { return fullName; }

    public void setBankAccountId(String bankAccountId) {
        if (bankAccountId == null || bankAccountId.isBlank() || bankAccountId.length() > 100) {
            throw new IllegalArgumentException("A valid bank account ID is required");
        }
        this.bankAccountId = bankAccountId;
    }
}
