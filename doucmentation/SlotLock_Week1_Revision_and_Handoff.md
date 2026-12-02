# SlotLock — Java + Spring Boot Revision Notes and New-Chat Handoff

**Progress through 19 November 2026**  
**Project:** SlotLock — single-capacity appointment-slot booking REST API  
**Stack planned:** Java 21+, Spring Boot (Web, Data JPA), PostgreSQL, Spring Transactions, JUnit and PostgreSQL integration tests. Redis is outside the MVP.

> **Status discipline:** “Runtime verified” means an actual HTTP response was shown in this chat. “Source reviewed” means the Java code was inspected but no compile/run result was shown for that exact version.

## 1. What I have learned and implemented

### Java classes and objects
- A **class** is a blueprint; `new Slot(...)` constructs an **object**.
- **Instance fields** store per-object state: `id`, `name`, `available`.
- `private` supports **encapsulation**: outside classes do not directly access these fields.
- A **constructor** initializes state. `this.id = id` means *assign the parameter `id` to this object's field `id`*.
- **Getters** take no arguments: `getId()`, `getName()`, and the conventional boolean getter `isAvailable()`.
- A **static** method belongs to the class; an **instance** method works with a particular object. Getters for individual slots are instance methods.
- Java types used: `int` (primitive integer), `boolean` (primitive true/false), `String` (reference type), `Integer` (nullable integer wrapper). For the in-memory predefined slots, `int` IDs are fine.
- Name variables in **camelCase**: `customerName`, not `CustomerName`.

### Lists and references
- `List<Slot>` is a list of Slot references; `List<String>` is a list of strings. You cannot add a `String` to `List<Slot>`.
- `new ArrayList<>()` creates an `ArrayList`; `slots.add(new Slot(1, "Morning slot", true))` creates and adds a Slot.
- A **for-each** loop to traverse these objects is `for (Slot slot : slots)`.
- `==` compares primitive `int` values; `=` assigns a value.
- **Reference assignment:** `List<Slot> copy = slots;` creates *no* list copy; both variables refer to the same list.
- **Shallow copy:** `new ArrayList<>(slots)` makes a new list but holds references to the *same Slot objects*. `copy.clear()` does not clear the original list; mutating a shared Slot object could still be visible from both lists if that object exposed mutation operations.
- **Deep copy:** create a new list **and new Slot objects** with copied values. More generally, nested mutable objects must also be copied to make the structure independent.
- `private final List<Slot> slots` prevents reassigning the list reference after initialization, **not** `slots.add(...)`.
- **Variable shadowing pitfall:** inside a constructor, `List<Slot> slots = new ArrayList<>();` declares a new local variable; `this.slots = new ArrayList<>();` initializes the existing field.

### Spring Boot and REST architecture
- Existing flow: **HTTP request → `SlotController` → `SlotService` → `SlotRepository` → response**.
- `@RestController`: Spring MVC controller whose return values become HTTP response bodies (typically JSON).
- `@GetMapping("/slots")`: handles `GET /slots`.
- `@GetMapping("/slots/{id}")`: handles a path parameter, such as `GET /slots/2`.
- `@PathVariable("id") int id`: extracts `2` from the URL and converts it to Java `int`; the client must request `/slots/2`, **not** `/slots/{2}`.
- `@Service`: identifies service-layer Spring-managed bean.
- `@Repository`: identifies repository-layer Spring-managed bean (currently in-memory; it is **not** JPA yet).
- **Constructor injection:** Spring supplies dependencies through constructor parameters; e.g. a `SlotService` receives a `SlotRepository`, while a `SlotController` receives a `SlotService`.
- Spring MVC commonly uses **Jackson** to serialize Java objects into JSON. Public getters expose properties like `id`, `name`, `available`.
- `return` exits a method with a result. `throw` raises an exception; `ResponseStatusException(HttpStatus.NOT_FOUND, "Slot not found")` results in a 404 handled by Spring.
- Architecture improvement for later: currently the repository throws the HTTP-specific 404 exception; a more decoupled design would keep HTTP concerns out of the repository and map missing data to a 404 in a service/controller exception-handling layer. **Do not block the next feature on this refactor.**

## 2. Code patterns I can recall in an interview

**Plain Java Slot model (source reviewed):**

```java
package slotlock;

public class Slot {
    private int id;
    private String name;
    private boolean available;

    public Slot(int id, String name, boolean available) {
        this.id = id;
        this.name = name;
        this.available = available;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public boolean isAvailable() { return available; }
}
```

**Repository methods (the latest submitted repository code):**

```java
private final List<Slot> slots;

public SlotRepository() {
    this.slots = new ArrayList<>();
    slots.add(new Slot(1, "Morning slot", true));
    slots.add(new Slot(2, "Afternoon slot", true));
    slots.add(new Slot(3, "Evening slot", false));
}

public List<Slot> getAllSlots() {
    return new ArrayList<>(slots); // shallow defensive copy
}

public Slot getSlot(int id) {
    for (Slot slot : slots) {
        if (slot.getId() == id) {
            return slot;
        }
    }
    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Slot not found");
}
```

The actual repository class includes `@Repository`, imports, and the `slotlock` package declaration.

**Latest Booking model submitted (source reviewed, naming cleanup still recommended):**

```java
package slotlock;

public class Booking {
    private int id;
    private int slotId;
    private String CustomerName;

    public Booking(int id, int slotId, String CustomerName) {
        this.id = id;
        this.slotId = slotId;
        this.CustomerName = CustomerName;
    }

    public int getId() { return id; }
    public int getSlotId() { return slotId; }
    public String getCustomerName() { return CustomerName; }
}
```

This Booking code is functionally consistent, **but rename the field and constructor parameter `CustomerName` to `customerName`**, plus the assignment and getter return reference. The user has not yet posted the cleaned-up version or its compilation output. No JPA annotations/setters yet.

## 3. Verified HTTP behavior (actual curl outputs)

**GET `/slots` — runtime verified, 17 November 2026:**

```http
HTTP/1.1 200
Content-Type: application/json

[{"id":1,"name":"Morning slot","available":true},{"id":2,"name":"Afternoon slot","available":true},{"id":3,"name":"Evening slot","available":false}]
```

**GET `/slots/2` — runtime verified, 18 November 2026:**

```http
HTTP/1.1 200
Content-Type: application/json

{"id":2,"name":"Afternoon slot","available":true}
```

**GET `/slots/1` — runtime verified, 18 November 2026:**

```http
HTTP/1.1 200
Content-Type: application/json

{"id":1,"name":"Morning slot","available":true}
```

**GET `/slots/11` — runtime verified, 18 November 2026:**

```http
HTTP/1.1 404
Content-Type: application/json

{"timestamp":"2026-11-18T11:58:07.788Z","status":404,"error":"Not Found","path":"/slots/11"}
```

PowerShell requests: `curl.exe -i "http://localhost:8080/slots/2"`.

**Do not claim yet:** POST bookings, cancellation, persistence across restarts, or concurrency-safe behavior. These are not implemented or runtime-verified in the visible conversation.

## 4. Mistake log — what to avoid

| Earlier mistake | Correct mental model |
|---|---|
| `static` getters | Getters for object-specific fields should be instance methods |
| `getId(int id) { return id; }` | A getter reads a stored field; `getId()` needs no arguments |
| Adding a string to `List<Slot>` | Construct `new Slot(id, name, available)` |
| Re-declaring a field inside constructor | Use `this.slots = ...` to initialize the field |
| `for (int slot : slots)` | Loop element type matches `List<Slot>`: `for (Slot slot : slots)` |
| `slots.getId` | The list has no Slot getter; use `slot.getId()` on each Slot object |
| `return id` in a method declared to return `Slot` | Return a matching `slot` object |
| `return null` inside the loop | Complete the search first; handle not found after the loop |
| `geSlotbyId` / `geSlotById` / `getSlotById` mix-ups | Exact Java method spelling/case/arguments must match |
| `/slot/{id}` vs `/slots/{id}` | Use consistent resource path `/slots/{id}` |
| Curling `/slots/{2}` | The braces occur only in the Spring mapping declaration; call `/slots/2` |
| `CustomerName` as a variable | Use conventional Java camelCase `customerName` |

## 5. Interview flashcards

1. **Why `private` fields?** Encapsulation: keep object state controlled, expose only needed accessors.
2. **Why `this.id = id`?** Distinguishes the instance field from the constructor's parameter.
3. **Static vs instance method?** Static belongs to class; instance method can read a particular object's fields.
4. **Why `List<Slot>` instead of `List<String>`?** A Slot encapsulates ID, name, and availability together.
5. **What is shallow copying?** New list, same referenced Slot objects.
6. **Does `copy.clear()` mutate `slots` after `new ArrayList<>(slots)`?** No; different list structures.
7. **What is constructor injection?** Spring supplies a collaborator to a bean's constructor so dependencies are explicit.
8. **What does `@PathVariable` do?** Binds a URL path segment to a controller parameter.
9. **Why JSON without writing JSON manually?** Spring MVC delegates object serialization to a JSON converter such as Jackson.
10. **How does this project produce a 404 for missing slot?** Repository iterates all slots; if none matches, throws `ResponseStatusException(HttpStatus.NOT_FOUND, ...)`.
11. **Why not yet claim concurrency-safe booking?** In-memory APIs and sequential HTTP tests do not establish atomic booking correctness under simultaneous requests; real PostgreSQL constraints, transactions, and concurrent integration tests are still required.

## 6. Current project files / location

Work in `D:\slotlock\src\main\java\slotlock\` (the `slotlock` Java package). Known files from the learning project:

- `Slot.java`
- `SlotRepository.java`
- `SlotService.java`
- `SlotController.java`
- `Booking.java`
- `SlotlockApplication.java`

Other files shown earlier include `Main.java`, `pom.xml`, `mvnw.cmd`, tests, and resources. For now it is acceptable to keep the new booking classes in the same package, then organize packages later.

## 7. Exact next task for the new chat

**Task: Implement the in-memory `BookingRepository.java` independently.**

1. First, tidy `Booking.java`: rename `CustomerName` to `customerName` consistently. Compile with `./mvnw.cmd clean compile` in PowerShell (or `\.\mvnw.cmd clean compile`).
2. Create `BookingRepository.java` inside `src/main/java/slotlock`.
3. Add `@Repository` and imports for `List` / `ArrayList`.
4. Declare `private final List<Booking> bookings;`.
5. Initialize the list in the constructor using `this.bookings = new ArrayList<>();`.
6. Implement `public void save(Booking booking)` to add an object to the list.
7. Implement `public List<Booking> getAllBookings()` to return a defensive list copy.
8. Share code for review. Then implement `BookingService` and `BookingController` with `POST /bookings`, learn `@PostMapping` / `@RequestBody`, generate booking IDs server-side, and return an appropriate creation response. Implement GET booking and cancellation, then migrate to PostgreSQL/JPA.

**Key project goal:** one successful booking per capacity-one slot. Initial in-memory booking implementation is a learning checkpoint, *not* evidence of concurrency protection. The strongest resume milestone will be a PostgreSQL-backed implementation that rejects conflicting concurrent bookings, supported by real integration tests.

## 8. Roadmap to resume-ready SlotLock

- **Finished and verified:** list slots, retrieve slot by ID, 404 for missing slot.
- **Now:** booking model naming cleanup; in-memory booking repository and `POST /bookings`.
- **Then:** GET/cancel booking, slot availability and validation, API status codes.
- **Next:** PostgreSQL, JPA mapping/repositories and database persistence.
- **Core differentiator:** race conditions, ACID, transaction boundaries, unique constraints, pessimistic/optimistic locking as appropriate; concurrent integration testing with PostgreSQL/Testcontainers.
- **Polish:** reproducible build, tests, README, API examples, architecture and trade-offs, error handling, interview walkthrough.

---

## Copy-paste prompt to start the next chat

> I'm continuing SlotLock, my Java 21/Spring Boot booking backend. I finished and runtime-verified `GET /slots`, `GET /slots/{id}` (e.g. `/slots/2` returns 200 JSON), and missing slot 404 using `ResponseStatusException` in the in-memory `SlotRepository`. My `Slot` model has `id`, `name`, `available`; `Booking.java` has `id`, `slotId`, `CustomerName`, a constructor and correct parameterless getters; I still need to rename `CustomerName` to `customerName` and compile. Next, help me independently implement `BookingRepository.java` with `@Repository`, a final `List<Booking>`, `save(Booking)` and `getAllBookings()`; then proceed rapidly to `BookingService`, `POST /bookings`, cancellation, PostgreSQL/JPA, and concurrency tests. Don't write an entire feature for me; give compact explanations, focused tasks and reviews. Keep an evidence-based progress tracker. My goal is a complete, resume-ready concurrency-safe booking API.
