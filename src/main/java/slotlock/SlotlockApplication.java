package slotlock;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SlotlockApplication {

	public static void main(String[] args) {
		ApplicationContext context = SpringApplication.run(SlotlockApplication.class, args);

		SlotService service1 = context.getBean(SlotService.class);
		SlotService service2 = context.getBean(SlotService.class);
		service1.getAllSlots();
		boolean isSameInstance = service1 == service2;
		System.out.println("Are service1 and service2 the same instance? " + isSameInstance);
	}
	
}
