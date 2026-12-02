package slotlock;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;

import java.util.List;




@RestController 

public class SlotController {
     
    private final SlotService slotService;

    public SlotController (SlotService slotService){
        this.slotService = slotService;
    }

    @GetMapping("/slots")
    public List<Slot> getSlots(){
        return slotService.getAllSlots();
    }
    @GetMapping("/slots/{id}")
    public Slot getSlotById(@PathVariable("id") Long id) {
        return slotService.getSlotById(id);
    
    }
    @PostMapping("/slots")
    @ResponseStatus(HttpStatus.CREATED)
    public Slot createSlot(@RequestBody Slot slot){
        return slotService.createSlot(slot);
    }
    

}
