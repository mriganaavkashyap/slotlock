# SlotLock — Week 1 Interview Revision Notes

**Progress checkpoint:** 4 November 2026  
**Stack verified:** Java 21.0.8 · Spring Boot 4.1.2 · Maven · embedded Tomcat on port 8080  
**Current milestone:** Java foundations + Spring dependency injection **completed and verified**. REST controllers are **next**, not yet implemented.

> **One-minute recap:** A Java **class** defines an object. A **constructor** prepares it and can receive objects it needs. `SlotService` depends on `SlotRepository`. **Dependency injection** means supplying that repository from outside rather than constructing it inside the service. Spring's **IoC container** creates and wires managed objects (**beans**) discovered using annotations such as `@Service` and `@Repository`. `ApplicationContext.getBean(...)` retrieves them. By default, Spring beans are **singleton-scoped per application context**, so repeated lookups generally return the same object. A shared singleton is **not automatically thread-safe**.

---

## 1. Java fundamentals we practiced

| Concept | Remember it as | SlotLock connection |
|---|---|---|
| **Class** | Blueprint containing fields, constructors, and methods | `SlotService`, `SlotRepository` |
| **Object** | Instance of a class | A repository created with `new SlotRepository()` |
| **Reference** | Variable that refers to an object | `SlotService service1` |
| **Constructor** | Runs during object creation; supplies initial dependencies | `SlotService(SlotRepository repository)` |
| **Method** | A named operation on a class/object | `printSlotName()`, `getslotName()` |
| **Field** | State held by an object | `private final SlotRepository repository;` |
| **`private`** | Accessible within the declaring class | Protects the repository field |
| **`final` field** | Assigned once, then cannot be reassigned | Prevents replacing the injected repository reference |
| **`public`** | Accessible from other code where the type is visible | `public class SlotService` |
| **`void`** | Method returns no value | `printSlotName()` |
| **`String`** | Text value | `"Morning slot"` |
| **`boolean`** | `true` or `false` | `isSameInstance` |
| **`==` on references** | Tests whether references point to the *same object* | `service1 == service2` |
| **Package** | Namespace organizing Java types | `package slotlock;` |
| **Import** | Allows use of a type by its short name | `import org.springframework.context.ApplicationContext;` |

### C++ / TypeScript reminders

- `new SlotRepository()` constructs an object; `SlotRepository repository` declares a reference variable, not a fresh object.
- Java's `import` lets you refer to another package's type; unlike C++ `#include`, it does not paste a header's content into the source.
- `final` on an object reference stops **reassignment of the reference**; it does **not** make the referenced object immutable or thread-safe. Compare with TypeScript's `const` binding (a useful analogy, not identical semantics).
- An **interface** describes an API/contract. We have used `ApplicationContext` (an interface); repository interfaces and test doubles will come later.

### Small syntax habits

- Java convention: methods use **lowerCamelCase**. Rename `getslotName()` to `getSlotName()` when convenient, and update its caller.
- A Java source file starts with `package`, then `import` statements, then type declarations.
- If Java says **`ApplicationContext cannot be resolved to a type`**, first check its import: `org.springframework.context.ApplicationContext`.
- A successful compile means the source compiles; it **does not necessarily prove** Spring runtime wiring works.

---

## 2. Our working SlotLock design

```text
SlotlockApplication
    |
    | starts Spring Boot
    v
Spring ApplicationContext (IoC container)
    | creates/manages beans and injects dependencies
    |
    +-- SlotService  (@Service)
           |
           | constructor receives
           v
        SlotRepository (@Repository)
           |
           v
        "Morning slot"
```

### Repository — data access role

```java
package slotlock;

import org.springframework.stereotype.Repository;

@Repository
public class SlotRepository {
    public String getslotName() {
        return "Morning slot";
    }
}
```

**Remember:** Our repository currently returns a fixed in-memory value; it is **not yet connected to PostgreSQL**. `@Repository` identifies a persistence-role component, registers it for component scanning, and supports persistence exception translation in appropriate cases.

### Service — business logic role

```java
package slotlock;

import org.springframework.stereotype.Service;

@Service
public class SlotService {
    private final SlotRepository repository;

    // Constructor injection
    public SlotService(SlotRepository repository) {
        this.repository = repository;
    }

    public void printSlotName() {
        String slotName = repository.getslotName();
        System.out.println("Slot Name: " + slotName);
    }
}
```

**Trace it:** `printSlotName()` → calls repository's `getslotName()` → receives `"Morning slot"` → prints it.

### Application entry point — exercise verified

```java
package slotlock;

import org.springframework.context.ApplicationContext;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class SlotlockApplication {
    public static void main(String[] args) {
        ApplicationContext context =
            SpringApplication.run(SlotlockApplication.class, args);

        SlotService service1 = context.getBean(SlotService.class);
        SlotService service2 = context.getBean(SlotService.class);
        service1.printSlotName();

        boolean isSameInstance = service1 == service2;
        System.out.println(
            "Are service1 and service2 the same instance? " + isSameInstance);
    }
}
```

**Actual verified output:**

```text
Slot Name: Morning slot
Are service1 and service2 the same instance? true
```

---

## 3. Dependency injection (DI) — interview essentials

**Dependency:** An object a class needs to do its work. `SlotService` depends on `SlotRepository`.

**Constructor injection:** Give a class its dependency as a constructor parameter.

```java
// Manual construction + manual dependency injection:
SlotRepository repo = new SlotRepository();
SlotService service = new SlotService(repo);

// Spring-managed lookup (our learning exercise):
SlotService springService = context.getBean(SlotService.class);
```

**Key distinction:** DI is a general Java design technique; **Spring automates object construction, wiring, and lifecycle management**. Spring did not invent constructor injection.

**Why prefer constructor injection?**

1. Dependencies are **visible** in the constructor.
2. The class does not decide **how its collaborators are constructed**.
3. Test code can supply compatible test implementations/mocks.
4. Required dependencies can be assigned to `final` fields.
5. It avoids scattering object-creation logic throughout the application.

**Nuance:** Constructor injection with a **concrete class** still couples your service to that type. Depending on an **interface** can improve substitutability. Do not say DI eliminates *all* coupling.

### Interview-ready answer

> Dependency injection supplies an object's dependencies from the outside instead of having the object create them itself. It makes dependencies explicit, simplifies configuration, and improves testability and maintainability. In Spring Boot, the IoC container can instantiate components and pass their dependencies through constructors.

---

## 4. IoC, beans, and Spring annotations

- **IoC (Inversion of Control):** Instead of application code manually coordinating every object's creation and wiring, a framework/container controls that process.
- **Spring bean:** An object registered and managed by the Spring container.
- **ApplicationContext:** Spring interface for accessing the container and its beans.
- **Component scanning:** Spring discovers eligible annotated classes within configured packages. Our application and component classes live in `slotlock`.

| Annotation | What it means | What it does **not** mean |
|---|---|---|
| `@SpringBootApplication` | Marks the Boot application and enables Boot configuration plus component scanning | Doesn't itself define your booking logic |
| `@Service` | Marks a service-layer component for Spring management | Doesn't make service operations transactional or thread-safe |
| `@Repository` | Marks a persistence/data-access component for Spring management | Doesn't automatically connect our current class to a database |

**Constructor rule:** With exactly **one constructor**, Spring can use it for injection without `@Autowired`.

**What if a required repository bean is missing?** Under ordinary required-constructor-injection behavior, Spring **fails startup** because it cannot satisfy the dependency; it does not invent an unregistered bean or silently inject `null`.

### How Spring wires our application (simplified)

1. `SpringApplication.run(...)` starts Boot and creates the application context.
2. Component scanning finds `SlotRepository` and `SlotService`.
3. Spring registers/creates required beans.
4. When creating `SlotService`, Spring resolves the constructor parameter `SlotRepository` and supplies the bean.
5. `context.getBean(SlotService.class)` retrieves the managed service.

---

## 5. Singleton scope, identity, and concurrency

**Default:** Most ordinary Spring-managed beans are **singleton scoped**: typically one bean instance **per bean definition, per Spring application context**.

```java
SlotService a = context.getBean(SlotService.class);
SlotService b = context.getBean(SlotService.class);
System.out.println(a == b);  // true in our verified project
```

Contrast with:

```java
SlotRepository a = new SlotRepository();
SlotRepository b = new SlotRepository();
System.out.println(a == b);  // false: different objects
```

**Avoid this misunderstanding:** Spring singleton ≠ one global object across every JVM/application context; it is a container scope. Repeated `getBean()` calls normally retrieve the existing singleton, rather than construct a new object.

### Booking concurrency preview — critical for SlotLock

```text
Request A ----> shared SlotService ----> booking logic
Request B ----> shared SlotService ----> booking logic
                 (may overlap in time)
```

- A singleton service **may be used by multiple request threads simultaneously**.
- A singleton is **not inherently thread-safe**.
- Avoid mutable per-request booking fields stored directly on a shared service.
- **Do not claim SlotLock prevents double booking yet.** Correctness will later need PostgreSQL constraints/transactions/locking and real concurrent integration tests.

**Interview answer:** Two users can call methods on the same singleton `SlotService` instance concurrently; singleton scope alone does not serialize requests or prevent race conditions.

---

## 6. Maven and runtime verification

From `D:\slotlock` in PowerShell:

```powershell
.\mvnw.cmd clean compile    # compile Java code
.\mvnw.cmd spring-boot:run # launch the Spring Boot app
```

We also ran:

```powershell
java -cp target\classes slotlock.Main
```

**Important difference:** Running the ordinary `Main` class can show **manual** constructor injection; running `SlotlockApplication` through Spring Boot exercises the **Spring container**.

**Verified startup details:**

- `Starting SlotlockApplication using Java 21.0.8`
- `Tomcat initialized with port 8080 (http)`
- `Root WebApplicationContext: initialization completed`
- `Tomcat started on port 8080`
- `Started SlotlockApplication ...`

These messages show the web application started. The later `Slot Name...` and `true` output specifically demonstrated working bean lookup/injection and singleton identity.

### Troubleshooting cards

| Symptom | First check |
|---|---|
| `ApplicationContext cannot be resolved to a type` | Missing `import org.springframework.context.ApplicationContext;` |
| `SlotRepository cannot be resolved to a type` | Package, filename, import, IDE Java project state, compile errors |
| Constructor undefined | Does the constructor signature match the arguments and type names? |
| Spring cannot find a bean | Component annotation, package scanning, bean configuration |
| Compile succeeds but Spring fails startup | Runtime configuration / bean dependency failure |
| Port 8080 already in use | Another process may already be using that port |

---

## 7. Interview flashcards — answer aloud before revealing notes

1. **Class vs object?** A class is a type/blueprint; an object is its instance.
2. **Why use a constructor?** To initialize an object and receive required dependencies.
3. **What is a dependency?** Another object that a class needs to do its job.
4. **What is dependency injection?** Supplying dependencies from outside the dependent object.
5. **Is DI exclusive to Spring?** No; Java constructors can implement it manually.
6. **What does the Spring IoC container do?** Registers, creates, wires, and manages beans.
7. **Difference between `@Service` and `@Repository`?** Both register Spring components but indicate different architectural roles; `@Repository` also has persistence-related behavior.
8. **Why can the constructor omit `@Autowired`?** Spring supports automatic injection for a single constructor.
9. **What is `ApplicationContext`?** An interface exposing Spring application-context and bean access functionality.
10. **Why did `service1 == service2` return `true`?** Both references pointed to the same singleton service bean.
11. **Is a `final` field deeply immutable?** No; only reassignment of that field is prevented.
12. **Does singleton mean thread-safe?** No.
13. **What happens if a required constructor dependency cannot be found?** Spring usually fails to create the bean and startup fails.
14. **Does successful compilation prove dependency injection works?** No; runtime verification is needed.
15. **Why is constructor injection good for testing?** Tests can supply type-compatible dependencies without letting the service construct them itself.

### Explain this code in 30 seconds

```java
private final SlotRepository repository;

public SlotService(SlotRepository repository) {
    this.repository = repository;
}
```

Suggested answer: *The service declares a required `SlotRepository` dependency. Its constructor receives a repository reference from outside and assigns it to a private final field. Spring can supply the managed repository bean when it creates the service. This keeps construction separate from service logic and makes dependencies explicit.*

### Mistake log — points worth remembering

- **Mistake:** Expected a new bean for each `getBean()` call (selected A). **Correction:** Default scope is singleton; the verified identity comparison returned `true`.
- **Mistake:** `ApplicationContext` type not found. **Correction:** Import `org.springframework.context.ApplicationContext`.
- **Mistake to avoid:** Treating manual `Main` execution as proof of Spring DI. **Correction:** Start Spring Boot and check managed bean behavior.
- **Style improvement:** Prefer `getSlotName()` over `getslotName()`.

---

## 8. Where we go next (not yet implemented)

**Week 1, next lesson:** HTTP and REST controllers; `@RestController`, `@GetMapping`, request/response basics; implement and test the first **`GET /slots`** endpoint independently.

**Future roadmap:** Week 2 — JPA/PostgreSQL and booking CRUD. Week 3 — race conditions, transactions, isolation, locks, constraints, concurrent PostgreSQL tests. Week 4 — integration tests, API error handling, docs, architecture, and interviews.

**Do not confuse a tutorial endpoint that returns `"Morning slot"` with a booking engine that enforces one booking per slot.** That correctness guarantee is still ahead.

---

## 9. Five-minute revision routine

1. **Minute 1:** Recite class → object → constructor → reference.
2. **Minute 2:** Explain why `SlotService` accepts `SlotRepository` in its constructor.
3. **Minute 3:** Draw `ApplicationContext → SlotService → SlotRepository` and define each annotation.
4. **Minute 4:** Explain `getBean()`, `==`, and the singleton result.
5. **Minute 5:** Explain why two simultaneous booking requests can still race, then answer 3 flashcards without notes.

**Core memory hook:** **Create → Inject → Manage → Retrieve → Share ≠ Thread-safe.**
