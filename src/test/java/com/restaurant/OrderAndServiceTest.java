package com.restaurant;

import com.restaurant.exception.InvalidCustomerException;
import com.restaurant.exception.InvalidMenuItemException;
import com.restaurant.exception.InvalidOrderStateException;
import com.restaurant.exception.ItemNotFoundException;
import com.restaurant.exception.OrderNotFoundException;
import com.restaurant.model.Customer;
import com.restaurant.model.MenuItem;
import com.restaurant.model.MenuItemFactory;
import com.restaurant.model.MenuItemType;
import com.restaurant.model.OrderStatus;
import com.restaurant.payment.CashPayment;
import com.restaurant.payment.CreditCardPayment;
import com.restaurant.service.Menu;
import com.restaurant.service.Order;
import com.restaurant.service.RestaurantService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OrderAndServiceTest {

    private RestaurantService service;
    private LocalDateTime baseTime;

    @BeforeEach
    void setUp() {
        service = new RestaurantService();
        baseTime = LocalDateTime.of(2026, 12, 10, 21, 30);

        MenuItemFactory factory = new MenuItemFactory();
        service.getMenu().addItem(factory.createMenuItem(MenuItemType.FOOD, "F1", "Kebab", 200.0, false));
        service.getMenu().addItem(factory.createMenuItem(MenuItemType.DRINK, "D1", "Ayran", 20.0, true));
        service.getMenu().addItem(factory.createMenuItem(MenuItemType.DESSERT, "S1", "Kunefe", 100.0, false));

        service.registerCustomer(new Customer("C1", "Bahaa", "05550001122"));
    }

    @Test
    void menuAddsRetrievesFiltersAndRemovesItems() {
        Menu menu = service.getMenu();
        assertEquals(3, menu.getAllItems().size());

        List<MenuItem> drinks = menu.getItemsByType(MenuItemType.DRINK);
        assertEquals(1, drinks.size());
        assertEquals("Ayran", drinks.get(0).getName());

        menu.removeItem("D1");
        assertEquals(2, menu.getAllItems().size());
        assertThrows(ItemNotFoundException.class, () -> menu.getItemById("D1"));
    }

    @Test
    void menuRejectsNullDuplicateAndUnknownItems() {
        Menu menu = service.getMenu();
        MenuItemFactory factory = new MenuItemFactory();

        assertThrows(InvalidMenuItemException.class, () -> menu.addItem(null));
        assertThrows(InvalidMenuItemException.class, () -> menu.getItemsByType(null));
        assertThrows(InvalidMenuItemException.class,
                () -> menu.addItem(factory.createMenuItem(MenuItemType.FOOD, "F1", "Duplicate", 50.0, true)));
        assertThrows(ItemNotFoundException.class, () -> menu.getItemById("MISSING"));
    }

    @Test
    void orderCalculatesSubtotalTaxAndTotalAccurately() {
        Order order = service.createOrder("O1", "C1", baseTime);
        service.addItemToOrder("O1", "F1");
        service.addItemToOrder("O1", "D1");
        service.addItemToOrder("O1", "S1");

        // Subtotal: 200 + (20 + 15) + 100 = 335.0
        assertEquals(335.0, order.calculateSubtotal(), 0.001);
        assertEquals(33.5, order.calculateTax(), 0.001);
        assertEquals(368.5, order.calculateTotal(), 0.001);
    }

    @Test
    void orderRemovesSpecificItemAndRecalculatesTotal() {
        Order order = service.createOrder("O1", "C1", baseTime);
        service.addItemToOrder("O1", "F1");
        service.addItemToOrder("O1", "S1");
        assertEquals(2, order.getItems().size());

        order.removeItem("S1");
        assertEquals(1, order.getItems().size());
        assertEquals(200.0, order.calculateSubtotal(), 0.001);
        assertThrows(ItemNotFoundException.class, () -> order.removeItem("S1"));
    }

    @Test
    void orderRejectsInvalidConstructorArguments() {
        Customer customer = service.getCustomerById("C1");

        assertThrows(InvalidOrderStateException.class, () -> new Order("", customer, baseTime));
        assertThrows(InvalidCustomerException.class, () -> new Order("O9", null, baseTime));
        assertThrows(InvalidOrderStateException.class, () -> new Order("O9", customer, null));
    }

    @Test
    void orderThrowsWhenAccessingPaymentBeforeCheckout() {
        Order order = service.createOrder("O1", "C1", baseTime);
        assertThrows(InvalidOrderStateException.class, order::getPayment);
    }

    @Test
    void fullOrderLifecycleWithCashCheckoutUpdatesRevenue() {
        Order order = service.createOrder("O1", "C1", baseTime);
        assertEquals(OrderStatus.OPEN, order.getStatus());

        service.addItemToOrder("O1", "F1");
        service.checkoutOrder("O1", "P1", new CashPayment(250.0), baseTime.plusMinutes(15));

        assertEquals(OrderStatus.PAID, order.getStatus());
        assertEquals(30.0, order.getPayment().getChangeAmount(), 0.001);
        assertEquals(220.0, service.calculateTotalRevenue(), 0.001);
    }

    @Test
    void paidOrderBlocksFurtherModificationsCancellationOrRepayment() {
        Order order = service.createOrder("O2", "C1", baseTime);
        service.addItemToOrder("O2", "F1");
        service.checkoutOrder("O2", "P2", new CreditCardPayment("Bahaa", "1111222233334444"), baseTime.plusMinutes(5));

        assertThrows(InvalidOrderStateException.class, () -> service.addItemToOrder("O2", "D1"));
        assertThrows(InvalidOrderStateException.class, () -> order.removeItem("F1"));
        assertThrows(InvalidOrderStateException.class, () -> service.cancelOrder("O2"));
        assertThrows(InvalidOrderStateException.class,
                () -> service.checkoutOrder("O2", "P3", new CashPayment(300.0), baseTime.plusMinutes(10)));
    }

    @Test
    void cancelledOrderBlocksModificationsAndExcludesFromRevenue() {
        Order order = service.createOrder("O3", "C1", baseTime);
        service.addItemToOrder("O3", "F1");
        service.cancelOrder("O3");

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertEquals(0.0, service.calculateTotalRevenue(), 0.001);
        assertThrows(InvalidOrderStateException.class, () -> service.addItemToOrder("O3", "D1"));
        assertThrows(InvalidOrderStateException.class, () -> service.cancelOrder("O3"));
    }

    @Test
    void emptyOrderCannotBeCheckedOut() {
        service.createOrder("O4", "C1", baseTime);
        assertThrows(InvalidOrderStateException.class,
                () -> service.checkoutOrder("O4", "P4", new CashPayment(100.0), baseTime.plusMinutes(2)));
    }

    @Test
    void serviceAggregatesRevenueAcrossMultiplePaidAndOpenOrders() {
        service.createOrder("O1", "C1", baseTime);
        service.addItemToOrder("O1", "F1"); // 200 + 20 tax = 220
        service.checkoutOrder("O1", "P1", new CashPayment(220.0), baseTime.plusMinutes(5));

        service.createOrder("O2", "C1", baseTime.plusMinutes(10));
        service.addItemToOrder("O2", "S1"); // 100 + 10 tax = 110
        service.checkoutOrder("O2", "P2", new CreditCardPayment("Bahaa", "9999888877776666"), baseTime.plusMinutes(15));

        service.createOrder("O3", "C1", baseTime.plusMinutes(20));
        service.addItemToOrder("O3", "D1"); // Remains OPEN, excluded from revenue

        assertEquals(3, service.getAllOrders().size());
        assertEquals(330.0, service.calculateTotalRevenue(), 0.001);
    }

    @Test
    void serviceRejectsDuplicateRegistrationsAndUnknownLookups() {
        assertThrows(InvalidCustomerException.class, () -> service.registerCustomer(null));
        assertThrows(InvalidCustomerException.class,
                () -> service.registerCustomer(new Customer("C1", "Duplicate", "05559998877")));
        assertThrows(InvalidCustomerException.class, () -> service.getCustomerById("UNKNOWN"));

        assertThrows(InvalidOrderStateException.class, () -> service.createOrder("", "C1", baseTime));
        service.createOrder("O1", "C1", baseTime);
        assertThrows(InvalidOrderStateException.class, () -> service.createOrder("O1", "C1", baseTime));
        assertThrows(OrderNotFoundException.class, () -> service.getOrderById("UNKNOWN"));
    }
}