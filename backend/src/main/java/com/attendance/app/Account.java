package com.attendance.app;
import jakarta.persistence.*;

@Entity
@Table(name="accounts", uniqueConstraints={@UniqueConstraint(columnNames="email"), @UniqueConstraint(columnNames="roll_number")})
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) Long id;
    @Column(nullable=false, length=100) String name;
    @Column(nullable=false, length=160) String email;
    @Column(nullable=false) String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false) Role role;
    @Column(name="roll_number", length=40) String rollNumber;
    @Column(nullable=false) boolean active = true;
    protected Account() {}
    Account(String name,String email,String passwordHash,Role role,String rollNumber) {
        this.name=name; this.email=email; this.passwordHash=passwordHash; this.role=role; this.rollNumber=rollNumber;
    }
}
