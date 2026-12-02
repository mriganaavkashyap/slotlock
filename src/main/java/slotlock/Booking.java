package slotlock;

import jakarta.persistence.*;
import java.time.OffsetDateTime;

@Entity
@Table(name = "bookings")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Matches the exact column name 'slotid' you created in psql
    @Column(name = "slotid", nullable = false)
    private Long slotId;

    @Column(name = "customer_name", nullable = false, length = 100)
    private String customerName;

    @Column(name = "customer_email", nullable = false, length = 255)
    private String customerEmail;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    // Required by Hibernate
    protected Booking() {
    }

    public Booking(Long slotId, String customerName, String customerEmail) {
        this.slotId = slotId;
        this.customerName = customerName;
        this.customerEmail = customerEmail;
        this.status = "ACTIVE";
    }

    // Runs automatically right before Hibernate inserts a new row
    @PrePersist
    public void ensureDefaultStatus() {
        if (this.status == null || this.status.isBlank()) {
            this.status = "ACTIVE";
        }
    }

    public void cancel() {
        this.status = "CANCELLED";
    }

    public Long getId() { return id; }
    public Long getSlotId() { return slotId; }
    public String getCustomerName() { return customerName; }
    public String getCustomerEmail() { return customerEmail; }
    public String getStatus() { return status; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}