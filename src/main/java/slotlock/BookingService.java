package slotlock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final SlotRepository slotRepository;

    public BookingService(BookingRepository bookingRepository, SlotRepository slotRepository) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
    }

    public List<Booking> getAllBooking() {
        return bookingRepository.findAll();
    }

    @Transactional
    public Booking createBooking(Booking booking) {
        if (booking.getSlotId() == null || !slotRepository.existsById(booking.getSlotId())) {
            throw new IllegalArgumentException("Slot does not exist");
        }

        try {
            // saveAndFlush sends the INSERT to PostgreSQL immediately so any
            // unique index violation is caught right here inside the try block
            return bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            // Triggered by uq_active_booking_per_slot when an ACTIVE booking already exists
            throw new IllegalStateException("Slot already booked");
        }
    }

    @Transactional
    public void cancelBooking(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking does not exist"));

        if ("CANCELLED".equals(booking.getStatus())) {
            throw new IllegalStateException("Booking is already cancelled");
        }

        // Flip status to CANCELLED; @Transactional automatically saves this change on commit
        booking.cancel();
    }
}