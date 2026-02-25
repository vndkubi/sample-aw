# Coding Standards Context

## Prompting and Exploration Rules
- Start general, then add specific constraints.
- Avoid ambiguity; reference explicit files/symbols.
- Use examples (inputs/outputs/tests) to reduce misunderstanding.
- Break large requests into small verifiable steps.
- Keep chat history focused on the current task.
- Research the codebase before proposing implementation.

## Java 11 Features to Use
- `var` for local variable type inference (when type is obvious)
- `Optional` for nullable return values
- Stream API for collection processing
- `String.isBlank()`, `String.strip()`
- `List.of()`, `Map.of()` for immutable collections
- `HttpClient` for HTTP calls (alternative to JAX-RS Client)

## Jakarta EE 8 Annotations Reference

### CDI
- `@Inject` – Dependency injection
- `@ApplicationScoped` – One instance per application
- `@RequestScoped` – One instance per HTTP request
- `@Produces` – Factory method for CDI
- `@Qualifier` – Custom qualifier for disambiguation

### JAX-RS
- `@Path` – URL path mapping
- `@GET`, `@POST`, `@PUT`, `@DELETE` – HTTP methods
- `@PathParam`, `@QueryParam`, `@HeaderParam` – Parameter binding
- `@Consumes`, `@Produces` – Media type
- `@Valid` – Trigger Bean Validation

### JPA
- `@Entity`, `@Table` – Entity mapping
- `@Id`, `@GeneratedValue` – Primary key
- `@Column`, `@JoinColumn` – Column mapping
- `@OneToMany`, `@ManyToOne`, `@ManyToMany` – Relationships
- `@NamedQuery` – Pre-defined JPQL queries
- `@Enumerated(EnumType.STRING)` – Enum mapping

### Bean Validation
- `@NotNull`, `@NotBlank`, `@NotEmpty`
- `@Size(min, max)`, `@Min`, `@Max`
- `@Pattern(regexp)`, `@Email`
- `@Past`, `@Future`, `@PastOrPresent`

## Error Handling Pattern
```
Controller catches → Logic exceptions → maps to HTTP Response
Logic catches     → DAO/Client exceptions → wraps in business exception
DAO/Client throws → Technical exceptions
```

## Package Import Order
1. `javax.*` / `jakarta.*`
2. Third-party libraries
3. Project packages (`com.apple.wallet.*`)
4. `java.*`
