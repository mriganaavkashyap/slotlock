package slotlock;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Entity
@Table(name = "slots")
public class Slot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    // 1. Required by Hibernate to create Slot objects when reading rows from PostgreSQL
    protected Slot() {
    }

    // 2. Constructor used when creating a new Slot in Java
    public Slot(String title, OffsetDateTime startsAt, OffsetDateTime endsAt, BigDecimal price) {
        this.title = title;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.price = price;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public OffsetDateTime getStartsAt() { return startsAt; }
    public OffsetDateTime getEndsAt() { return endsAt; }
    public BigDecimal getPrice() { return price; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}