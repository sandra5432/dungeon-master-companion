package com.pardur.model;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, length = 255)
    private String password;

    @Column(nullable = false, length = 10)
    private String role = "USER";

    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(name = "color_hex", nullable = false, length = 7)
    private String colorHex = "#888888";

    @org.hibernate.annotations.ColumnDefault("false")
    @Column(name = "mcp_enabled", nullable = false)
    private boolean mcpEnabled;

    @org.hibernate.annotations.ColumnDefault("0")
    @Column(name = "mcp_access_version", nullable = false)
    private long mcpAccessVersion;

    public long getMcpAccessVersion() { return mcpAccessVersion; }
    public void revokeMcpAccess() { mcpTokenHash = null; mcpAccessVersion++; }

    @Column(name = "mcp_token_hash", length = 64, unique = true)
    private String mcpTokenHash;

    public boolean isMcpEnabled() { return mcpEnabled; }
    public void setMcpEnabled(boolean enabled) { this.mcpEnabled = enabled; }
    public String getMcpTokenHash() { return mcpTokenHash; }
    public void setMcpTokenHash(String hash) { this.mcpTokenHash = hash; }

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Integer getId() { return id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isMustChangePassword() { return mustChangePassword; }
    public void setMustChangePassword(boolean mustChangePassword) { this.mustChangePassword = mustChangePassword; }
    public String getColorHex() { return colorHex; }
    public void setColorHex(String colorHex) { this.colorHex = colorHex; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
