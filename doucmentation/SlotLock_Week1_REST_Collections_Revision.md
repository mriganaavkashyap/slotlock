# SlotLock — Week 1 Revision Notes: REST Controllers, Collections & JSON

**Progress as of 6 November 2026**  
**Stack:** Java 21, Spring Boot 4.1.2, Spring Web, in-memory repository.  
**Scope:** Lessons in this chat, building on earlier Java/OOP, Spring IoC and dependency injection work.  
**Next lesson:** Model a `Slot` as a Java object with `id`, `name`, and `available` fields.

> **60-second interview recap:** A client sends `GET /slots` to Spring Boot. Spring MVC dispatches it to a method marked `@GetMapping("/slots")` inside `@RestController`. Spring constructor-injects `SlotService` into the controller and `SlotRepository` into the service. The repository stores three slot names in an instance field and returns a defensive `ArrayList` copy. Each layer returns `List<String>`. Spring MVC's configured JSON message converter serializes that list into a JSON array in an HTTP `200` response. We tested this with `curl.exe -i`.

## 1. HTTP and REST — must remember

- **HTTP request:** Sent by client; includes method (e.g. `GET`), path (e.g. `/slots`) and headers.
- **HTTP response:** Sent by server; contains status code, headers and usually a body.
- **`GET`** reads resources; **`POST`** creates; **`PUT`** replaces; **`PATCH`** partially updates; **`DELETE`** deletes/cancels (depending on API design).
- Useful response codes: **200 OK**, **201 Created**, **400 Bad Request**, **404 Not Found**, **409 Conflict**, **500 Internal Server Error**.
- `GET http://localhost:8080/slots` sends a request to the locally running app on port 8080.
- `curl.exe -i http://localhost:8080/slots` displays **response headers and body** in PowerShell.
- The Java method name does **not** determine the URL; the route mapping does.

### Annotations explained

| Annotation | Why it exists |
|---|---|
| `@RestController` | Marks class as a Spring MVC controller whose handler return values are written to HTTP response bodies. Combines `@Controller` and `@ResponseBody` behavior. It is also discovered as a Spring bean. |
| `@GetMapping("/slots")` | Maps an HTTP GET request at `/slots` to that Java method. |
| `@Service` | Marks business-service class for Spring component scanning / management. |
| `@Repository` | Marks a data-access component for Spring management (with additional exception-translation semantics when applicable). In our project this is **our own in-memory class**, not Spring Data JPA yet. |

**Spring MVC request path:** Client → embedded web server → Spring MVC `DispatcherServlet` → matched controller method → service → repository → return value → HTTP message converter → client.

## 2. Constructor injection, IoC and singleton beans

- **Dependency** = an object a class needs to perform its job (controller needs service, service needs repository).
- **Constructor injection** = require that dependency as a constructor parameter. **Spring IoC container** creates/discovers the managed beans and wires them together.
- In a Spring bean with **one constructor**, `@Autowired` on that constructor is not necessary.
- Prefer `private final SlotService slotService;` and constructor assignment `this.slotService = slotService;`.
- `this.slotService` = field of this controller; `slotService` = constructor parameter.
- `final` prevents reassigning the **reference**, not mutating the referenced object; does **not** make it immutable or thread-safe.
- `new SlotService(...)` inside the controller creates a separate plain Java object, not automatically the Spring-managed singleton. This tightly couples construction to the controller and can bypass container-mediated features such as transaction proxies.
- Constructor injection makes dependencies explicit and makes unit tests easier (you can pass a test replacement).
- Earlier you verified `context.getBean(SlotService.class)` twice returned identical references (`service1 == service2` was `true`) because of default singleton scope.
- **Singleton ≠ thread-safe**: simultaneous HTTP requests may execute methods on the same service object. Spring does not automatically serialize them.

**Memorable answer:** *"Constructor injection lets the container provide dependencies instead of a class creating them itself; that reduces construction coupling and improves testability."*

## 3. Separation of concerns — three layers

```text
GET /slots
    |
SlotController.getSlots()             handles HTTP mapping/response
    |
SlotService.getSlotName()            delegates application behavior
    |
SlotRepository.getAllSlots()         owns in-memory slot data
    |
List<String> -> back through service/controller
    |
Spring MVC JSON conversion -> HTTP response
```

- Controller: HTTP interface, should not own storage details.
- Service: business/application logic, may delegate to repository.
- Repository: accesses/stores data; for now, in memory.
- Java method names **can differ across classes**; what matters is that the called method exists and the types match.
- **Current code naming works**: controller `getSlots()` calls service `getSlotName()`, which calls repository `getAllSlots()`. Later, consider renaming service method to `getAllSlots()` for clarity.

## 4. Java collections — `List<String>` vs `String[]`

```java
List<String> slotNames = new ArrayList<>();
slotNames.add("Morning slot");
slotNames.add("Afternoon slot");
slotNames.add("Evening slot");
System.out.println(slotNames.get(0)); // Morning slot
System.out.println(slotNames.size()); // 3
```

- `List` = **interface**; `ArrayList` = **concrete implementation** backed by a resizable array.
- `List<String>` = list restricted to `String` elements (generics); `<>` = diamond operator for type inference.
- Favor `List<String> names = new ArrayList<>();` (program to an interface).
- `String[]` is an array (fixed length); `List<String>` is a collection interface (can grow/shrink). They are **not directly interchangeable**.
- Common operations: `add()`, `get(index)`, `size()`, `remove()`.
- Java lists are zero-indexed, like C++ `std::vector` and TypeScript arrays.
- `ArrayList` is **not inherently thread-safe** for concurrent mutations.
- Avoid `new ArrayList<String>() {{ add(...); }}` **double-brace initialization**: it creates an anonymous subclass and uses an instance initializer; normal `.add()` is clearer.
- `String.join(", ", names)` creates **one string**, not a list or JSON array.

### Original type mismatch you fixed

```java
public String[] getSlotName() {
    List<String> slotNames = new ArrayList<>();
    return slotNames; // COMPILATION ERROR: List<String> != String[]
}
```

**Fix for this project:** Set the method's declared return type to `List<String>`. An array conversion (`slotNames.toArray(new String[0])`) is possible but unnecessary here.

## 5. Instance fields, constructors and defensive copies

- **Local variable** declared *inside a method*: a new list is created each time that method executes if it uses `new ArrayList<>()`.
- **Instance field** declared *in the class, outside methods*: stored with the repository object and persists between calls while that object exists.
- Your `SlotRepository` stores one `private final List<String> slotNames` field initialized in the `SlotRepository()` constructor.
- Its `getAllSlots()` uses `return new ArrayList<>(slotNames);` to return a **defensive (shallow) copy**.
- `receivedSlots.clear()` then clears the returned copy, **not** the repository's internal list.
- `first == second` tests **same object reference**; `first.equals(second)` tests list contents in order.
- With two fresh copies of the same content: `first == second` → `false`; `first.equals(second)` → `true`.
- A defensive copy is **not** a locking strategy and does not make concurrent modifications safe.
- This in-memory state disappears on application restart; no database persistence yet.

### Reviewed repository code

```java
package slotlock;

import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.ArrayList;

@Repository
public class SlotRepository {
    private final List<String> slotNames;

    public SlotRepository() {
        slotNames = new ArrayList<>();
        slotNames.add("Morning slot");
        slotNames.add("Afternoon slot");
        slotNames.add("Evening slot");
    }

    public List<String> getAllSlots() {
        return new ArrayList<>(slotNames);
    }
}
```

## 6. Return values, printing and JSON serialization

- `System.out.println(value)` prints to the **server terminal**; it does **not** itself form the HTTP response.
- `return value;` returns a value to the Java caller. Controller return values are written to HTTP responses by Spring MVC.
- If a method says `public List<String> ...`, it must return a compatible list value on normal completion, not a `String` or `String[]`.
- Java `List.toString()` prints e.g. `[Morning slot, Afternoon slot, Evening slot]` (not valid JSON string elements).
- With JSON support configured, Spring MVC's **HTTP message converter** serializes a controller's `List<String>` as e.g. `["Morning slot","Afternoon slot","Evening slot"]` with `Content-Type: application/json`.
- `String.join()` is **not** JSON serialization. Avoid manually constructing JSON for this endpoint.
- A returned `String` was earlier delivered as `text/plain`; returning the collection produces JSON in your verified configuration.

### Latest verified service and controller behavior

Service (method name as last shared):

```java
public List<String> getSlotName() {
    List<String> slotName = repository.getAllSlots();
    System.out.println("Slot Name: " + slotName);
    return slotName;
}
```

Controller (method body as last shared):

```java
@GetMapping("/slots")
public List<String> getSlots() {
    return slotService.getSlotName();
}
```

**Optional cleanup later:** Rename service `getSlotName()` to `getAllSlots()`, local `slotName` to `slotNames`, and remove the debugging print. Update callers together.

## 7. Real evidence — what actually passed

**Earlier first endpoint:** `GET /slots` returned `HTTP/1.1 200`, `text/plain`, body `Morning slot` — verified via PowerShell curl.

**Latest JSON endpoint:**

```http
GET /slots HTTP/1.1

HTTP/1.1 200
Content-Type: application/json
Content-Length: 48

["Morning slot","Afternoon slot","Evening slot"]
```

- Confirmed end-to-end `SlotController → SlotService → SlotRepository` return flow.
- Confirmed real Spring MVC JSON serialization and HTTP status.
- Console trace: `Slot Name: [Morning slot, Afternoon slot, Evening slot]` came from `System.out.println`, and is **not the JSON response**.
- **Not yet tested:** booking, cancellation, database persistence, transaction correctness, or concurrent booking safety.

## 8. Mistake log — revise these before interviews

| Mistake / confusion | What you learned |
|---|---|
| `String[]` return type for `List<String>` | Types must match or be explicitly converted. |
| `printSlotName()` returning a value | Name methods after what they do; printing and returning are distinct. |
| `getSlotName()` vs `getAllSlots()` across layers | Names need not match across layers, but callers must reference exact existing names. |
| Double-brace list initialization | Avoid anonymous subclass; use ordinary `ArrayList` and `.add()`. |
| Recreating a list inside each repository getter | A method-local list is new per call; an instance field retains data per repository instance. |
| Exposing internal mutable list | Return defensive copy to limit external mutation. |
| Console `List.toString()` mistaken for JSON | Spring MVC converter generates actual JSON response. |
| Assuming singleton means safe concurrency | One shared bean may be entered by many request threads; no automatic synchronization. |

## 9. Interview flashcards — test yourself out loud

1. **What does `@RestController` do?** Registers a Spring MVC controller and writes handler return values to response bodies.
2. **What does `@GetMapping("/slots")` do?** Maps `GET /slots` to the annotated handler method.
3. **What is a `DispatcherServlet`?** Spring MVC's central request dispatcher, which finds the appropriate handler.
4. **What is constructor injection?** A class receives required dependencies through its constructor; Spring wires managed beans.
5. **Why not `new SlotService()` in the controller?** It constructs an unmanaged, separately coupled object and bypasses normal Spring bean provisioning/proxies.
6. **Is `@Autowired` mandatory on a single constructor?** No.
7. **Does `final` mean thread-safe?** No; it only prevents reassignment of the reference.
8. **Can two requests use one singleton service simultaneously?** Yes; singleton scope does not provide locking.
9. **Why use `List<String>` rather than `ArrayList<String>` for a field/return type?** Depend on the interface, so implementations may change.
10. **Difference between `String[]` and `List<String>`?** Fixed-length array vs collection interface with resizable implementations; distinct Java types.
11. **What is defensive copying?** Return a new collection rather than exposing internal mutable storage.
12. **Does defensive copying guarantee concurrent safety?** No.
13. **Difference between `==` and `equals()` for lists?** Reference identity vs ordered element equality.
14. **Why does `println(list)` differ from JSON response?** Java `toString()` formatting vs Spring's JSON serializer.
15. **Who converts `List<String>` to JSON?** Spring MVC with a configured JSON HTTP message converter.
16. **What did we verify using curl?** HTTP 200, `application/json`, the three-slot JSON array; end-to-end read-only API behavior.
17. **What remains before claiming SlotLock is safe?** Real booking APIs, PostgreSQL constraints/transactions, and concurrent integration tests.

## 10. Five-minute recall drill

Without looking at the code, explain:

1. The route for `GET /slots` and what each layer does.
2. Why Spring can inject `SlotService` into `SlotController` without `@Autowired`.
3. Why `List<String>` is not `String[]`.
4. Why the repository's field is created in its constructor and why its getter returns a copy.
5. Why `Content-Type: application/json` was the final proof that the response was JSON, rather than console output.

If you can answer these aloud and reimplement the three classes without pasting, this material is interview-ready at the fundamentals level.

## 11. Next-chat handoff (copy and paste)

> I'm continuing my SlotLock Java Spring Boot learning project. I completed and runtime-verified Week 1 REST controller and Java collections lessons: `@RestController`, `@GetMapping`, HTTP request/response, constructor injection, controller→service→in-memory repository, `List<String>`/`ArrayList`, instance fields, defensive copies, and Spring MVC JSON serialization. `curl.exe -i http://localhost:8080/slots` returned HTTP 200, `Content-Type: application/json`, and `["Morning slot","Afternoon slot","Evening slot"]`. My current code uses `SlotController.getSlots()` → `SlotService.getSlotName()` → `SlotRepository.getAllSlots()`. Next: Lesson 8, design a plain Java `Slot` object with ID, name and availability; teach fields, constructors, encapsulation, getters, `int`/`Integer`/`boolean`, `List<Slot>`, and JSON object serialization. Follow Explain → Visualize → Predict → Let me implement → Test → Review → Interview question. Don't write the full implementation; I will code it myself. No JPA or concurrency implementation yet.

---

**Evidence caveat:** We reviewed your code and HTTP output; we have not run your project ourselves or independently validated concurrency behavior. Your next step is learning object modeling, **not** claiming booking safety.
