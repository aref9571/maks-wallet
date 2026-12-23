package io.github.aref9571.maks.account;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "accounts")
public class Account {

    @Id private UUID id;

    private UUID userId;
    private String accountNumber;
    private String name;

    @Enumerated(EnumType.STRING)
    private AccountType type;

    @Enumerated(EnumType.STRING)
    private AccountStatus status;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String currency;

    private long balanceMinor;

    @Version private Long version;

    private Instant createdAt;
    private Instant updatedAt;

    protected Account() {}

    public static Account openCustomer(
            UUID userId, String accountNumber, String name, Clock clock) {
        Account account = new Account();
        account.id = UUID.randomUUID();
        account.userId = userId;
        account.accountNumber = accountNumber;
        account.name = name;
        account.type = AccountType.CUSTOMER;
        account.status = AccountStatus.ACTIVE;
        account.currency = "EUR";
        Instant now = clock.instant();
        account.createdAt = now;
        account.updatedAt = now;
        return account;
    }

    public UUID id() {
        return id;
    }

    public UUID userId() {
        return userId;
    }

    public String accountNumber() {
        return accountNumber;
    }

    public String name() {
        return name;
    }

    public AccountType type() {
        return type;
    }

    public AccountStatus status() {
        return status;
    }

    public String currency() {
        return currency;
    }

    public long balanceMinor() {
        return balanceMinor;
    }
}
