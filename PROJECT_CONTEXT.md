# SlotLock — Project Context, Architecture & Progress Summary

**Last code update observed:** 21 November 2026 (`target/classes` compiled 23 November 2026)  
**Workspace:** `D:\slotlock`  
**Artifact / Coordinates:** `com.slotlock:slotlock:0.0.1-SNAPSHOT`

---

## 1. Overall Project Context & Goal

**SlotLock** is a **single-capacity appointment-slot booking REST API** built in **Java 21** and **Spring Boot 4.1.2**.

- **Core domain rule:** One appointment slot can have **at most one active booking**.
- **Project purpose:** A structured backend learning and portfolio project progressing from core Java & Spring IoC/DI fundamentals -> in-memory REST API -> PostgreSQL & Spring Data JPA -> **concurrency-safe booking** (transactions, database uniqueness constraints, locking, and simultaneous-request integration tests).
- **Current stage:** **In-memory REST API MVP complete in source code.** Slot listing/lookup and Booking create/list/cancel endpoints with HTTP status mapping (`200`, `201`, `204`, `404`, `409`) are implemented using in-memory `ArrayList` repositories. PostgreSQL, JPA, transactions, and concurrency-safety mechanisms are **not yet added**.

---

## 2. Tech Stack & Build Setup

From [`pom.xml`](pom.xml), [`.mvn/wrapper/maven-wrapper.properties`](.mvn/wrapper/maven-wrapper.properties), and [`src/main/resources/application.properties`](src/main/resources/application.properties):

| Component | Version / Detail | Source |
|---|---|---|
| **Language** | Java 21 (`<java.version>21</java.version>`) | `pom.xml` |
| **Framework** | Spring Boot `4.1.2` (`spring-boot-starter-parent`) | `pom.xml` |
| **Web Stack** | `spring-boot-starter-webmvc` (embedded Tomcat on default port `8080`, Spring MVC, Jackson JSON) | `pom.xml` |
| **Test Stack** | `spring-boot-starter-webmvc-test` (JUnit 5 + Spring Boot Test) | `pom.xml` |
| **Build Tool** | Maven Wrapper `3.3.4` (`apache-maven-3.10.0`) via `./mvnw.cmd` / `./mvnw` | `.mvn/wrapper/maven-wrapper.properties` |
| **App Config** | `spring.application.name=slotlock` | `src/main/resources/application.properties` |
| **Database / Cache** | None yet (in-memory `ArrayList` only; PostgreSQL/JPA planned; Redis outside MVP) | `pom.xml`, `doucmentation/` |

### Full `pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
	xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 https://maven.apache.org/xsd/maven-4.0.0.xsd">
	<modelVersion>4.0.0</modelVersion>
	<parent>
		<groupId>org.springframework.boot</groupId>
		<artifactId>spring-boot-starter-parent</artifactId>
		<version>4.1.2</version>
		<relativePath/> <!-- lookup parent from repository -->
	</parent>
	<groupId>com.slotlock</groupId>
	<artifactId>slotlock</artifactId>
	<version>0.0.1-SNAPSHOT</version>
	<name>slotlock</name>
	<description/>
	<url/>
	<licenses>
		<license/>
	</licenses>
	<developers>
		<developer/>
	</developers>
	<scm>
		<connection/>
		<developerConnection/>
		<tag/>
		<url/>
	</scm>
	<properties>
		<java.version>21</java.version>
	</properties>
	<dependencies>
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc</artifactId>
		</dependency>

		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-webmvc-test</artifactId>
			<scope>test</scope>
		</dependency>
	</dependencies>

	<build>
		<plugins>
			<plugin>
				<groupId>org.springframework.boot</groupId>
				<artifactId>spring-boot-maven-plugin</artifactId>
			</plugin>
		</plugins>
	</build>

</project>
```

### Full `src/main/resources/application.properties`

```properties
spring.application.name=slotlock
```

---

## 3. Repository File Inventory

```text
D:\slotlock\
├── pom.xml                                  # Maven configuration (Java 21, Spring Boot 4.1.2, webmvc)
├── mvnw / mvnw.cmd                          # Maven wrapper scripts
├── booking.json                             # Test payload: {"id":1,"slotId":2,"customerName":"Rahul"}
├── booking-request.json                     # Test payload: {"id":2,"slotId":3,"customerName":"Amit"}
├── duplicate-booking.json                   # Test payload: {"id":3,"slotId":2,"customerName":"Amit"}
├── invalid-booking.json                     # Test payload: {"id":4,"slotId":999,"customerName":"Priya"}
├── HELP.md                                  # Default Spring Initializr reference links
├── doucmentation/                           # Existing learning & revision notes (through 21 Nov 2026)
│   ├── SlotLock_Week1_Interview_Revision.md
│   ├── SlotLock_Week1_REST_Collections_Revision.md
│   ├── SlotLock_Week1_Revision_and_Handoff.md
│   └── SlotLock_Booking_API_Learning_Notes.md
└── src/
    ├── main/
    │   ├── java/slotlock/
    │   │   ├── SlotlockApplication.java     # @SpringBootApplication entry point + singleton bean demo
    │   │   ├── Main.java                    # Standalone manual-DI demo (no Spring)
    │   │   ├── Slot.java                    # Slot domain model
    │   │   ├── SlotRepository.java          # In-memory slot store (3 seeded slots)
    │   │   ├── SlotService.java             # Slot business/delegation layer
    │   │   ├── SlotController.java          # REST endpoints for /slots
    │   │   ├── Booking.java                 # Booking domain model
    │   │   ├── BookingRepository.java       # In-memory booking store
    │   │   ├── BookingService.java          # Booking validation, creation, and cancellation
    │   │   └── BookingController.java       # REST endpoints & exception handlers for /bookings
    │   └── resources/
    │       └── application.properties       # Application name configuration
    └── test/
        └── java/slotlock/
            └── SlotlockApplicationTests.java # Default @SpringBootTest contextLoads() test
```

---

## 4. How Everything Is Built (Architecture & Implementation)

SlotLock follows a **3-layer Spring MVC architecture** inside the `slotlock` package, wired using **Spring IoC** and **constructor dependency injection**:

```text
HTTP Client (curl)
      │
      ▼
┌───────────────────┐      ┌─────────────────────┐
│  SlotController   │      │  BookingController  │   HTTP routing, @RequestBody,
│  /slots           │      │  /bookings          │   @ResponseStatus, @ExceptionHandler
└─────────┬─────────┘      └──────────┬──────────┘
          │                           │
          ▼                           ▼
┌───────────────────┐      ┌─────────────────────┐
│    SlotService    │      │   BookingService    │   Business rules & validation
└─────────┬─────────┘      └────┬───────────┬────┘
          │                     │           │
          ▼                     ▼           ▼
┌───────────────────┐      ┌─────────────────────┐
│  SlotRepository   │◄─────┤  BookingRepository  │   In-memory ArrayList storage
│  (3 seeded slots) │      │  (empty on startup) │
└───────────────────┘      └─────────────────────┘
```

### 4.1 Entry Points & Dependency Injection Demos

1. **[`SlotlockApplication.java`](src/main/java/slotlock/SlotlockApplication.java)**
   - Annotated with `@SpringBootApplication`, which enables auto-configuration and component scanning across `slotlock`.
   - Starts the Spring `ApplicationContext` via `SpringApplication.run(SlotlockApplication.class, args)`.
   - Keeps an early Week-1 verification snippet in `main`: retrieves `SlotService` twice via `context.getBean(SlotService.class)`, calls `service1.getSlotName()`, and prints `Are service1 and service2 the same instance? true` to demonstrate Spring's default **singleton** bean scope.
2. **[`Main.java`](src/main/java/slotlock/Main.java)**
   - Early non-Spring `main` class showing manual constructor injection: instantiates `new SlotRepository()`, passes it into `new SlotService(repository)`, and calls `service.getSlotName()`.

---

### 4.2 Slot Module

- **[`Slot.java`](src/main/java/slotlock/Slot.java)** — Plain Java data model:
  - Fields: `private int id`, `private String name`, `private boolean available`
  - Constructor: `Slot(int id, String name, boolean available)`
  - Getters: `getId()`, `getName()`, `isAvailable()` (serialized to JSON by Jackson)
- **[`SlotRepository.java`](src/main/java/slotlock/SlotRepository.java)** — `@Repository`:
  - Stores `private final List<Slot> slots = new ArrayList<>();` seeded in the constructor with:
    - `Slot(1, "Morning slot", true)`
    - `Slot(2, "Afternoon slot", true)`
    - `Slot(3, "Evening slot", false)`
  - `getAllSlots()`: returns a **shallow defensive copy** `new ArrayList<>(slots)`.
  - `getSlot(int id)`: iterates `slots`; throws `ResponseStatusException(HttpStatus.NOT_FOUND, "Slot not found")` if no ID matches.
  - `existBySlotId(int slotId)`: returns `true` if any slot matches `slotId`, else `false`.
- **[`SlotService.java`](src/main/java/slotlock/SlotService.java)** — `@Service`:
  - Constructor-injects `SlotRepository`.
  - `getSlotName()`: calls `repository.getAllSlots()`, logs to `System.out`, returns `List<Slot>`.
  - `geSlotById(int id)` *(note spelling)*: calls `repository.getSlot(id)`, logs to `System.out`, returns `Slot`.
- **[`SlotController.java`](src/main/java/slotlock/SlotController.java)** — `@RestController`:
  - `GET /slots` -> returns `List<Slot>` (HTTP `200 OK`, JSON array).
  - `GET /slots/{id}` -> binds `@PathVariable("id") int id`, returns `Slot` (HTTP `200 OK` JSON, or HTTP `404 Not Found` via `ResponseStatusException`).

---

### 4.3 Booking Module

- **[`Booking.java`](src/main/java/slotlock/Booking.java)** — Plain Java data model:
  - Fields: `private int id`, `private int slotId`, `private String customerName`
  - Constructor: `Booking(int id, int slotId, String customerName)`
  - Getters: `getId()`, `getSlotId()`, `getCustomerName()`
  - Jackson deserializes `@RequestBody` JSON directly into this constructor and serializes fields via the public getters.
- **[`BookingRepository.java`](src/main/java/slotlock/BookingRepository.java)** — `@Repository`:
  - Stores `private final List<Booking> bookings = new ArrayList<>();` (empty at startup, volatile across restarts).
  - `save(Booking booking)`: appends to `bookings`.
  - `getAllBookings()`: returns a shallow defensive copy `new ArrayList<>(bookings)`.
  - `existSlotById(int slotId)`: returns `true` if any saved booking has `booking.getSlotId() == slotId`.
  - `deleteById(int bookingId)`: removes matching entries via `bookings.removeIf(bookings -> bookings.getId() == bookingId)` and returns whether any entry was removed (`boolean`).
- **[`BookingService.java`](src/main/java/slotlock/BookingService.java)** — `@Service`:
  - Constructor-injects both `BookingRepository` and `SlotRepository`.
  - `getAllBooking()`: returns `bookingRepository.getAllBookings()`.
  - `createBooking(Booking booking)`:
    1. Checks `slotRepository.existBySlotId(slotId)` -> throws `IllegalArgumentException("Slot does not exist")` if missing.
    2. Checks `bookingRepository.existSlotById(slotId)` -> throws `IllegalStateException("Slot already booked")` if already taken.
    3. Calls `bookingRepository.save(booking)`.
  - `cancelBooking(int bookingId)`:
    - Calls `bookingRepository.deleteById(bookingId)` -> throws `IllegalArgumentException("Booking does not exist")` if nothing matched.
- **[`BookingController.java`](src/main/java/slotlock/BookingController.java)** — `@RestController` + `@RequestMapping("/bookings")`:
  - `POST /bookings`: `@ResponseStatus(HttpStatus.CREATED)` (`201`), accepts `@RequestBody Booking`, delegates to `bookingService.createBooking(booking)`, returns empty body (`void`).
  - `GET /bookings`: returns `List<Booking>` (`200 OK`, JSON array).
  - `DELETE /bookings/{id}`: `@ResponseStatus(HttpStatus.NO_CONTENT)` (`204`), binds `@PathVariable("id") int bookingId`, prints `"DELETE CONTROLLER REACHED: " + bookingId`, delegates to `bookingService.cancelBooking(bookingId)`.
  - Controller-scoped `@ExceptionHandler` mappings:
    - `IllegalStateException` -> `409 Conflict` (`HttpStatus.CONFLICT`, empty body)
    - `IllegalArgumentException` -> `404 Not Found` (`HttpStatus.NOT_FOUND`, empty body)

---

### 4.4 Implemented API Endpoints Summary

| Method | Path | Request Body | Success Response | Error Mapping |
|---|---|---|---|---|
| `GET` | `/slots` | — | `200 OK` JSON `List<Slot>` | — |
| `GET` | `/slots/{id}` | — | `200 OK` JSON `Slot` | `404 Not Found` (if slot ID missing) |
| `GET` | `/bookings` | — | `200 OK` JSON `List<Booking>` | — |
| `POST` | `/bookings` | JSON `Booking` | `201 Created` (empty body) | `404 Not Found` (slot missing), `409 Conflict` (slot already booked) |
| `DELETE` | `/bookings/{id}` | — | `204 No Content` (empty body) | `404 Not Found` (booking ID missing) |

---

## 5. What Has Been Done Chronologically

Based on source timestamps and the notes in `doucmentation/`:

1. **02 Nov 2026 — Project Bootstrap:** Initialized Spring Boot 4.1.2 / Java 21 Maven project (`pom.xml`, `application.properties`, `SlotlockApplicationTests.java`).
2. **04–06 Nov 2026 — Java Foundations, IoC & First Endpoint:**
   - Built `Main.java` (manual constructor injection) and `SlotlockApplication.java` (verified Spring singleton beans via `context.getBean(SlotService.class)`).
   - Built initial `SlotRepository` -> `SlotService` -> `SlotController` returning `List<String>` on `GET /slots` (`200 OK` JSON).
3. **16–18 Nov 2026 — `Slot` Model & Lookup Endpoint:**
   - Replaced `List<String>` with `Slot` objects (`id`, `name`, `available`).
   - Added `GET /slots/{id}` with `404 Not Found` via `ResponseStatusException`.
   - Runtime-verified `GET /slots`, `GET /slots/1`, `GET /slots/2` (`200`), and `GET /slots/11` (`404`).
4. **19–21 Nov 2026 — Full In-Memory Booking CRUD & HTTP Status Mapping (newer than the `doucmentation/` notes):**
   - Cleaned up `Booking.java` (`CustomerName` -> `customerName`).
   - Implemented `BookingRepository` (`save`, `getAllBookings`, `existSlotById`, `deleteById`).
   - Added `SlotRepository.existBySlotId(int)` and injected `SlotRepository` into `BookingService`.
   - Implemented `BookingService.createBooking` (slot existence check + duplicate slot check) and `cancelBooking`.
   - Updated `BookingController` with `@RequestMapping("/bookings")`, `201 Created` on `POST`, `204 No Content` on `DELETE /{id}`, and `@ExceptionHandler`s for `409 Conflict` and `404 Not Found`.
   - Created PowerShell curl JSON test fixtures (`booking.json`, `booking-request.json`, `duplicate-booking.json`, `invalid-booking.json`).
5. **23 Nov 2026 — Compilation:** Compiled `.class` artifacts for all 10 main classes and `SlotlockApplicationTests` exist under `target/`.

*(Note: `doucmentation/SlotLock_Booking_API_Learning_Notes.md` reflects progress as of 21 Nov before `201`, `409`, `404` slot validation, and `DELETE` were added; the actual Java source files already include all four.)*

---

## 6. Known Gaps, Current Limitations & Code Observations

### Architectural & Concurrency Gaps (Planned Next)
1. **No persistence:** `SlotRepository` and `BookingRepository` store data in `ArrayList`s; all bookings disappear on restart and slot data is hardcoded.
2. **Not concurrency-safe (Race Condition):**
   - `ArrayList` is not thread-safe.
   - `BookingService.createBooking` uses a non-atomic **check-then-act** sequence (`existSlotById` -> `save`). Two concurrent requests for the same slot can both pass the check before either saves.
3. **No automated test coverage:** `SlotlockApplicationTests.java` only contains an empty `contextLoads()` test. No unit tests, `MockMvc` tests, or concurrency tests exist yet. *(Note: `./mvnw.cmd test` was not executed in this documentation session due to sandbox file-lock restrictions on `~/.m2`.)*

### Specific Edge Cases / Cleanup Items in Current Code
1. **`Slot.isAvailable()` is ignored during booking:** `Slot(3, "Evening slot", false)` is marked `available = false`, and `booking-request.json` targets `slotId: 3`. However, `BookingService.createBooking` only calls `slotRepository.existBySlotId(slotId)`, not `slot.isAvailable()`, and saving/canceling a booking does not update `Slot.available`.
2. **Client-supplied `Booking.id` & no duplicate `bookingId` check:** Clients supply `id` in JSON instead of the server generating IDs. Two bookings for different slots with the same `booking.id` would both be accepted and both deleted together by `deleteById`.
3. **HTTP exception in Repository layer:** `SlotRepository.getSlot(int)` throws `ResponseStatusException(HttpStatus.NOT_FOUND, ...)`, coupling data access to HTTP status codes rather than handling missing records in the service/controller layer.
4. **Empty error response bodies:** `@ExceptionHandler` methods in `BookingController` return `void`, producing empty `404`/`409` bodies rather than structured JSON error details.
5. **Minor naming & debug artifacts:**
   - `SlotService.geSlotById` (typo: missing `t`)
   - `SlotRepository.existBySlotId` / `BookingRepository.existSlotById` (`exist` vs `exists`, and `existSlotById` vs `existsBySlotId`)
   - `BookingService.getAllBooking()` (singular) vs `BookingRepository.getAllBookings()` (plural)
   - `System.out.println` debug logs in `SlotlockApplication`, `SlotService`, and `BookingController`.

---

## 7. Next Milestones on the Roadmap

1. **In-Memory Hardening & Tests:**
   - Enforce `slot.isAvailable()` (or derive availability consistently), server-generated booking IDs, clean method naming, and structured error JSON via `@RestControllerAdvice`.
   - Add JUnit unit tests and `@WebMvcTest` / `MockMvc` tests covering `200`, `201`, `204`, `404`, and `409` scenarios.
2. **PostgreSQL + Spring Data JPA Migration:**
   - Add `spring-boot-starter-data-jpa`, PostgreSQL driver, and schema migrations (Flyway/Liquibase) to `pom.xml`.
   - Map `Slot` and `Booking` as JPA `@Entity` classes backed by `JpaRepository` interfaces.
3. **Concurrency Safety (Core Differentiator):**
   - Enforce single active booking per slot at the database level (unique constraint / partial unique index on active `slot_id`), wrap booking flows in `@Transactional`, apply appropriate locking (pessimistic `SELECT ... FOR UPDATE` or optimistic `@Version`), and handle constraint violations (`DataIntegrityViolationException` -> `409 Conflict`).
   - Prove concurrency correctness with multi-threaded integration tests (e.g., `ExecutorService` + `CountDownLatch` against real PostgreSQL / Testcontainers).
4. **Final Polish:** Reproducible `README.md`, `curl` examples, and clean startup without debug `System.out.println` code.
