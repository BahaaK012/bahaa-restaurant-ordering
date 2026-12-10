# Restaurant Ordering System

https://github.com/BahaaK012/bahaa-restaurant-ordering AND THIS IS THE REPO! this will look weird since this in github will make the repo link appear in the repo so everytime you click it you just go to the same place but you think you are going somehere new, yet you keep trying, hoping, but nothing.

A Java 17 domain model built around clean object-oriented design to handle restaurant menus, customer records, order lifecycles, and payment processing without relying on any console or UI layer.

## How the System Is Structured

- **`com.restaurant.model`**: Holds the core entities. `MenuItem` stands as an abstract base class extended by `Food`, `Drink`, and `Dessert`, where each item determines its own final price through `calculatePrice()`. `MenuItemFactory` takes charge of instantiating the proper item type upon request, alongside `Customer`, `MenuItemType`, and `OrderStatus`.
- **`com.restaurant.payment`**: Implements the Strategy pattern through the `PaymentStrategy` interface. `CashPayment` verifies tendered amounts and calculates change, while `CreditCardPayment` validates card details and masks sensitive digits before `Payment` records the transaction.
- **`com.restaurant.service`**: Governs the operational flow via `Menu`, `Order`, and `RestaurantService`. An order begins in the `OPEN` state, computes subtotal and a 10% tax rate, and transitions strictly to either `PAID` or `CANCELLED`, barring any further edits once closed.
- **`com.restaurant.exception`**: Replaces `null` returns and silent failures with explicit unchecked exceptions (`InvalidMenuItemException`, `InvalidCustomerException`, `InvalidOrderStateException`, `ItemNotFoundException`, `OrderNotFoundException`, and `PaymentFailedException`).

## Running the Test Suite

All domain rules, state transitions, and edge cases are verified with JUnit 5. Run the tests from the project root using Maven:

```bash
mvn test