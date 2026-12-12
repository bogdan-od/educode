package com.educode.educodeApi.models;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken implements BeforeRealUpdate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false, unique = true)
    private Session session;

    @Column(nullable = false, unique = true)
    private String token;

    @Column(nullable = false, columnDefinition = "TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6)")
    private LocalDateTime validUntil;

    @PrePersist
    public void prePersist() {
        if (this.validUntil == null) {
            this.validUntil = LocalDateTime.now().plus(30, TimeUnit.DAYS.toChronoUnit());
        }
    }

    @Override
    public void preRealUpdate() {
        this.validUntil = LocalDateTime.now().plus(30, TimeUnit.DAYS.toChronoUnit());
    }

    public RefreshToken() {}

    public RefreshToken(Long id, User user, Session session, String token, LocalDateTime validUntil) {
        this.id = id;
        this.user = user;
        this.session = session;
        this.token = token;
        this.validUntil = validUntil;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public LocalDateTime getValidUntil() {
        return validUntil;
    }

    public void setValidUntil(LocalDateTime validUntil) {
        this.validUntil = validUntil;
    }

    public Session getSession() {
        return session;
    }

    public void setSession(Session session) {
        this.session = session;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null) return false;
        if (org.hibernate.Hibernate.getClass(this) != org.hibernate.Hibernate.getClass(o)) return false;
        RefreshToken that = (RefreshToken) o;
        return id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}