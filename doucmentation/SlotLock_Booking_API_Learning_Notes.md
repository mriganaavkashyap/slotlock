# SlotLock — Booking API Learning Notes

**Stage:** In-memory booking API (Java 21 + Spring Boot)  
**Revision checkpoint:** 21 November 2026  
**Purpose:** Quick revision before coding, debugging, and Java/Spring Boot interviews.

> **Evidence rule:** “Verified” below means code compilation or an HTTP response was actually reported. “Code-reviewed” means the logic was inspected, but that alone is not a runtime test. We have **not** established concurrency safety.

## 1. What SlotLock is building

SlotLock is a REST API booking engine where **one appointment slot may have at most one active booking**. This stage uses an in-memory `ArrayList`; PostgreSQL, transactions, database uniqueness constraints, and real concurrent tests come later.

The architecture we used:

```text
HTTP client (curl)
      |
      v
BookingController  -- handles HTTP routes and JSON
      |
      v
BookingService     -- checks booking rules
      |
      v
BookingRepository  -- stores/reads Booking objects
      |
      v
ArrayList<Booking> -- temporary in-memory storage
```

`Booking` itself is a **data model**, not a service or Spring bean.

## 2. `Booking.java`: a Java object

The model we reviewed has these private fields:

```java
private int id;
private int slotId;
private String customerName;
```

It also has a constructor receiving all three fields and these parameterless getters: `getId()`, `getSlotId()`, `getCustomerName()`.

### Remember

- **Class** = blueprint/type; **object** = an instance created using `new`, e.g. `new Booking(1, 2, "Rahul")`.
- **`Booking`** (PascalCase) is the type name; **`booking`** is one object variable; **`bookings`** is the list of objects.
- `private` hides fields from direct outside access. Public getters expose values: basic **encapsulation**.
- `this.customerName = customerName;` distinguishes a field (`this.customerName`) from the constructor parameter (`customerName`).
- `booking.getId()` is the **booking ID**; `booking.getSlotId()` is the **slot being reserved**. These have different meanings.
- Java is **case-sensitive**: `Booking`, `booking`, `getAllBooking`, and `getAllBookings` are not interchangeable.
- Same-package Java classes (`package slotlock;`) can refer to each other without imports of one another.

**C++ analogy:** A `Booking` Java class resembles a C++ class, but Java `ArrayList<Booking>` stores references to Booking objects; `std::vector<Booking>` normally stores object values.

## 3. `BookingRepository.java`: storage layer

Key patterns you implemented:

```java
@Repository
public class BookingRepository {
    private final List<Booking> bookings = new ArrayList<>();

    public void save(Booking booking) {
        bookings.add(booking);
    }

    public List<Booking> getAllBookings() {
        return new ArrayList<>(bookings);
    }
}
```

- **`@Repository`**: marks the class as a Spring-managed data-access component.
- `List<Booking>` is the **interface** representing a collection of `Booking` objects.
- `ArrayList<>` is one implementation of `List`.
- `final` means the **field reference cannot be reassigned**, NOT that elements cannot be added.
- Initialize the collection **once**, rather than creating a new list on every call to `save()`.
- `void save(Booking booking)` takes **one existing `Booking` object**; it returns no result. Correct use: `repository.save(booking);`, *not* `booking = repository.save(booking);`.
- `new ArrayList<>(bookings)` creates a **shallow defensive copy**: a new list containing references to the same Booking objects. It protects the original list from direct add/remove changes through the returned list, but does **not** make it thread-safe.

### Duplicate check (sequential only)

You implemented the logic of a method to check whether any saved booking uses a slot ID:

```java
public boolean existsBySlotId(int slotId) {
    for (Booking booking : bookings) {
        if (booking.getSlotId() == slotId) {
            return true;
        }
    }
    return false;
}
```

**Naming note:** `existsBySlotId` is the recommended camelCase name. Earlier code used variants such as `ExistSlotById` and `existSlotById`; the declaration and call **must match exactly**. Your later compiled code had some matching method name, but its final spelling wasn't shown.

- Enhanced `for` loop: `for (Booking booking : bookings)` visits each stored object.
- `==` is appropriate for comparing `int` values.
- `return true` exits early when a matching slot is found; otherwise `false` is returned after the loop.

## 4. `BookingService.java`: business-logic layer

Important code patterns:

```java
@Service
public class BookingService {
    private final BookingRepository repository;

    public BookingService(BookingRepository repository) {
        this.repository = repository;
    }

    // Retrieval method delegates to repository.getAllBookings().
    // Creation method validates, then calls repository.save(booking).
}
```

- **`@Service`**: Spring manages this service as a bean.
- **Constructor dependency injection (DI)**: Spring supplies `BookingRepository` to the service. We don't create it inside the service with `new BookingRepository()`.
- A single constructor doesn't require `@Autowired`.
- DI makes dependencies visible and easier to substitute in tests.
- The controller should call the **service**; the service decides whether saving is allowed; the repository does storage.

### Current duplicate-booking rule

Your code-reviewed logic for `createBooking(Booking booking)`:

```java
int slotId = booking.getSlotId();
boolean alreadyBooked = repository.existsBySlotId(slotId); // spelling must match your repository
if (alreadyBooked) {
    throw new IllegalStateException("Slot already booked");
}
repository.save(booking);
```

- `if (alreadyBooked)` is simpler than `if (alreadyBooked == true)`.
- `throw` interrupts normal execution, so `save()` is not reached when a slot is already booked.
- **This does not yet check that the slot actually exists.**
- **This is not concurrency-safe.** A separate query followed by save is not an atomic operation.

## 5. `BookingController.java`: HTTP/REST layer

This is the **recommended, normalized controller pattern** based on the routes you tested (use the same retrieval method name in `BookingService`):

```java
@RestController
@RequestMapping("/")
public class BookingController {
    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("bookings")
    public void createBookings(@RequestBody Booking booking) {
        bookingService.createBooking(booking);
    }

    @GetMapping("bookings")
    public List<Booking> getAllBookings() {
        return bookingService.getAllBookings();
    }
}
```

The `/` + `bookings` mapping combination was observed working. The example above uses the **recommended** method name, but your last local service method spelling was not provided; align it before compiling. A cleaner future style is **class** `@RequestMapping("/bookings")` and methods `@PostMapping` / `@GetMapping` (no extra segment).

### What each annotation does

| Annotation | Responsibility |
| --- | --- |
| `@RestController` | Registers a REST HTTP controller; return values can become response bodies. |
| `@RequestMapping("/")` | Defines the base route for controller methods. |
| `@PostMapping("bookings")` | Handles HTTP POST to `/bookings`. |
| `@GetMapping("bookings")` | Handles HTTP GET to `/bookings`. |
| `@RequestBody` | Tells Spring to read/convert the HTTP request body into the declared Java type. |
| `@Service` | Registers service bean in Spring. |
| `@Repository` | Registers repository/data-access bean in Spring. |
| `@RequestParam` | Reads an HTTP query parameter, e.g. `?id=2` — **not** for injecting repositories. |

### Model vs service vs method argument

```java
// BOOKING is the type of data read from JSON:
public void createBookings(@RequestBody Booking booking) {
    // bookingService is the Spring-injected field (dependency).
    // booking is the incoming data object (argument).
    bookingService.createBooking(booking);
}
```

- **Method declaration:** `createBooking(Booking booking)` specifies *type + parameter name*.
- **Method call:** `createBooking(booking)` passes *only the expression/variable*.
- A controller method declared `void` should not `return` a call to another `void` method.
- A repository isn't supplied by the client, so don't write `@RequestParam BookingRepository ...`.

## 6. Jackson JSON conversion

A successful HTTP test showed that the running Spring Boot application converted request JSON into a `Booking` object.

- `@RequestBody` requests **body conversion**; it does **not** literally call Jackson itself.
- Spring MVC selects an appropriate **HTTP message converter** for `Content-Type: application/json`.
- In the running app, the JSON converter/Jackson was able to deserialize `Booking` despite its parameterized constructor. Different class/configuration changes may require explicit constructor mapping.
- When returning `List<Booking>` from a REST controller, Spring serializes the collection to JSON; Booking getters determine exposed properties.
- Jackson's `ObjectMapper` is the library component commonly performing Java ⇄ JSON mapping, but no explicit `new ObjectMapper()` call is needed in the controller.

## 7. Actual verification: what happened in the terminal

### Compile

```powershell
.\mvnw.cmd clean compile
```

**Verified:** `BUILD SUCCESS` on 20 Nov 2026, with `javac` targeting release 21 and 10 source files compiled.

### Create a JSON request file on Windows PowerShell

```powershell
Set-Content -Path booking.json -Encoding ascii -Value '{"id":1,"slotId":2,"customerName":"Rahul"}'
curl.exe -i -X POST http://localhost:8080/bookings -H "Content-Type: application/json" --data-binary "@booking.json"
```

**Verified:** POST responded `HTTP/1.1 200` with empty response body (`Content-Length: 0`). This matched the then-current `void` controller behavior. **HTTP 201 is not implemented/verified yet.**

### Retrieve bookings

```powershell
curl.exe -i http://localhost:8080/bookings
```

**Verified twice:**

1. `HTTP/1.1 200` with `[]` (empty list at that moment).
2. `HTTP/1.1 200` with:

```json
[{"id":1,"slotId":2,"customerName":"Rahul"}]
```

This is direct evidence that a saved booking was retrievable through the HTTP endpoint.

### Duplicate POST

A repeated POST was observed to return:

```http
HTTP/1.1 500 Internal Server Error
Content-Type: application/json
```

The likely cause is the service throwing `IllegalStateException("Slot already booked")`, but **the server stack trace was not provided**, so the cause is not yet proven. The correct planned API response is **409 Conflict**, not 500.

### Restart behavior

Bookings live in an `ArrayList` owned by an in-memory repository bean. Restarting the application creates fresh in-memory state, so data is not durable. A database will address persistence.

## 8. Why concurrency safety is still pending

This is the core **check-then-act race condition**:

```text
Time      Request A (Rahul)        Request B (Priya)
 t1       existsBySlotId(2) -> false
 t2                                  existsBySlotId(2) -> false
 t3       save(Rahul)
 t4                                  save(Priya)
Result: Two bookings for slot 2 can be stored.
```

Neither `final List`, defensive copying, nor the service's sequential `if` check prevents this. The initial MVP will use PostgreSQL with a proper uniqueness rule for active bookings, suitable transactions/locking strategies, and simultaneous-request integration tests. **Do not claim concurrency safety until those PostgreSQL tests pass.**

## 9. Evidence-based progress tracker

| Feature or learning milestone | Evidence/status |
| --- | --- |
| `Booking` model / constructor / getters | Code reviewed |
| Repository with `List`, `save`, defensive-copy retrieval | Code reviewed |
| Enhanced `for` and slot existence-in-bookings check | Code reviewed |
| Service DI and sequential duplicate rule | Code reviewed |
| Controller DI, POST and GET route logic | Code reviewed, compiled |
| Java 21 project compilation | **Verified: BUILD SUCCESS** |
| `POST /bookings` | **Verified: HTTP 200** |
| `GET /bookings` empty result | **Verified: HTTP 200 `[]`** |
| `GET /bookings` populated result | **Verified: HTTP 200 with Rahul booking** |
| Duplicate POST | **HTTP 500 observed; root cause needs log confirmation** |
| `201 Created` / `409 Conflict` responses | **Not yet implemented or verified** |
| Requested slot-existence validation | Pending |
| Booking cancellation | Pending |
| PostgreSQL / JPA / migrations / transactions | Pending |
| Concurrent booking integration tests | Pending; **not concurrency-safe yet** |

## 10. Mistake log — and the fix to remember

| Mistake encountered | Lesson learned |
| --- | --- |
| Using `Booking` for a list variable | Java conventions: type `Booking`, object `booking`, list `bookings` |
| Reassigning an uninitialized/`final` list inside `save()` | Initialize one field once; `final` prevents reference reassignment, not `add()` |
| Calling `booking.add(...)` | `.add()` is a list operation (`bookings.add(booking)`) |
| Supplying three primitives/values to `List.add()` | `List<Booking>.add()` expects one `Booking` instance |
| Assigning `repository.save()` to a variable | `void` methods produce no return value |
| Calling `save()` without the required parameter | Pass the `Booking` object |
| Comparing `booking.getId()` against `slotId` | Booking ID and slot ID are different concepts |
| Ignoring boolean result of `existsBySlotId(...)` | Use the result in an `if`, then reject or save |
| `@PostMapping("/bookings")` plus base `/bookings` | Spring combines paths; avoid `/bookings/bookings` |
| `@RequestBody BookingService` | JSON represents a `Booking`, not a service bean |
| Calling `createBooking(Booking booking)` | Types belong in declarations; calls use variables only |
| `@RequestParam BookingRepository` | HTTP query parameters are not DI dependencies |
| Controller accessing repository directly | Delegate controller → service → repository |
| `getAllBooking()` vs `getAllBookings()` | Keep Java method names exactly consistent |
| Interpreting `[]` as endpoint failure | HTTP 200 + `[]` = successful empty collection |
| Treating any exception as correct HTTP API design | Map duplicate resource conflict to 409, not generic 500 |

## 11. Fast interview revision: questions and short answers

1. **What is constructor injection?** Spring supplies a class's required dependency through its constructor. It supports explicit dependencies and easier testing.
2. **What does `final List<Booking>` mean?** The reference cannot be reassigned; list elements can still be added or removed.
3. **Why is `new ArrayList<>(bookings)` useful?** It returns a separate list, limiting direct external mutations of the repository's own list; it is only a shallow copy.
4. **`Booking` vs `BookingService`?** `Booking` is request/domain data. `BookingService` contains business operations and is Spring-managed.
5. **`@RequestBody` vs `@RequestParam`?** Body conversion versus values from HTTP query parameters.
6. **How is Jackson called?** Spring's HTTP message-conversion infrastructure invokes the JSON converter when reading JSON into `@RequestBody Booking`.
7. **Why does `GET /bookings` return JSON?** Spring serializes the controller's `List<Booking>` response; getters supply object properties.
8. **Why did the POST return 200 with no body?** The current POST handler returns `void` and hasn't been configured to respond with 201.
9. **Why should a duplicate booking be 409, not 500?** It is an expected domain conflict, not an unexpected server failure.
10. **Why is the present duplicate check unsafe under concurrency?** Two requests can both observe an unbooked slot before either one saves.
11. **Why is persistence needed?** In-memory Java collections disappear on application restart; PostgreSQL retains stored data.
12. **What evidence is required for a concurrency-safe resume claim?** Correct database constraints/transaction behavior and passing simultaneous-booking tests against real PostgreSQL.

## 12. Precisely where to resume

1. Add `@ResponseStatus(HttpStatus.CREATED)` to the **existing POST** handler (understand why it changes success status to 201). Compile and verify with a fresh POST after restart.
2. Inspect server logs for the previous duplicate's exception, then implement appropriate **409 Conflict** error mapping and verify.
3. Validate that a requested slot ID exists (use the existing SlotRepository/service architecture) and return 404 if missing.
4. Implement booking cancellation with a clear rule about releasing a slot; prove behavior with POST → DELETE → POST tests.
5. Move storage to PostgreSQL/JPA, then explore ACID, transactions, race conditions, unique constraints, locking, and PostgreSQL integration tests with two competing booking requests.

**Learning rule:** Continue teaching with focused Java/Spring concepts, small TODO exercises, code review, tests, mistake tracking, and interview questions. Do not provide an entire feature unless the learner explicitly asks after attempting it.
