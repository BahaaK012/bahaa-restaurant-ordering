package com.restaurant;

import com.restaurant.exception.InvalidCustomerException;
import com.restaurant.exception.InvalidMenuItemException;
import com.restaurant.exception.PaymentFailedException;
import com.restaurant.model.Customer;
import com.restaurant.model.Dessert;
import com.restaurant.model.Drink;
import com.restaurant.model.Food;
import com.restaurant.model.MenuItem;
import com.restaurant.model.MenuItemFactory;
import com.restaurant.model.MenuItemType;
import com.restaurant.payment.CashPayment;
import com.restaurant.payment.CreditCardPayment;
import com.restaurant.payment.Payment;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class MenuItemAndPaymentTest {

	@Test
    void factoryCreatesFoodWithSpicyFlagAndBasePrice() {
        MenuItemFactory factory = new MenuItemFactory();
        MenuItem burger = factory.createMenuItem(MenuItemType.FOOD, "F1", "Spicy Burger", 120.0, true);

        assertInstanceOf(Food.class, burger);
        assertEquals("F1", burger.getId());
        assertEquals("Spicy Burger", burger.getName());
        assertEquals(120.0, burger.calculatePrice(), 0.001);
    }

    @Test
    void factoryCreatesLargeAndRegularDrinksWithCorrectPricing() {
        MenuItemFactory factory = new MenuItemFactory();
        MenuItem largeCola = factory.createMenuItem(MenuItemType.DRINK, "D1", "Cola", 25.0, true);
        MenuItem regularCola = factory.createMenuItem(MenuItemType.DRINK, "D2", "Cola", 25.0, false);

        assertInstanceOf(Drink.class, largeCola);
        assertTrue(((Drink) largeCola).isLarge());
        assertFalse(((Drink) regularCola).isLarge());
        assertEquals(40.0, largeCola.calculatePrice(), 0.001);
        assertEquals(25.0, regularCola.calculatePrice(), 0.001);
    }

    @Test
    void factoryCreatesDessertWithNutAllergenInfo() {
        MenuItemFactory factory = new MenuItemFactory();
        MenuItem baklava = factory.createMenuItem(MenuItemType.DESSERT, "S1", "Baklava", 80.0, true);

        assertInstanceOf(Dessert.class, baklava);
        assertTrue(((Dessert) baklava).containsNuts());
        assertEquals(80.0, baklava.calculatePrice(), 0.001);
    }

    @Test
    void factoryRejectsNullMenuItemType() {
        MenuItemFactory factory = new MenuItemFactory();
        assertThrows(InvalidMenuItemException.class,
                () -> factory.createMenuItem(null, "X1", "Unknown", 50.0, false));
    }

    @Test
    void invalidMenuItemFieldsThrowInvalidMenuItemException() {
        assertThrows(InvalidMenuItemException.class, () -> new Food("", "Pizza", 100.0, true));
        assertThrows(InvalidMenuItemException.class, () -> new Food("F2", "   ", 100.0, false));
        assertThrows(InvalidMenuItemException.class, () -> new Drink("D3", "Tea", 0.0, false));
        assertThrows(InvalidMenuItemException.class, () -> new Dessert("S2", "Cake", -15.0, true));
    }

    @Test
    void customerCreationValidatesFieldsAndTrimsValues() {
        Customer customer = new Customer(" C1 ", " Bahaa ", " 05551234567 ");
        assertEquals("C1", customer.getId());
        assertEquals("Bahaa", customer.getName());
        assertEquals("05551234567", customer.getPhone());
    }

    @Test
    void invalidCustomerFieldsThrowInvalidCustomerException() {
        assertThrows(InvalidCustomerException.class, () -> new Customer("", "Bahaa", "05551234567"));
        assertThrows(InvalidCustomerException.class, () -> new Customer("C1", "   ", "05551234567"));
        assertThrows(InvalidCustomerException.class, () -> new Customer("C1", "Bahaa", null));
    }

    @Test
    void cashPaymentCalculatesExactAndSurplusChange() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 22, 0);

        Payment surplusPayment = new Payment("P1", 150.0, new CashPayment(200.0), now);
        assertEquals("CASH", surplusPayment.getMethodName());
        assertEquals(50.0, surplusPayment.getChangeAmount(), 0.001);
        assertEquals(now, surplusPayment.getPaidAt());

        Payment exactPayment = new Payment("P2", 150.0, new CashPayment(150.0), now);
        assertEquals(0.0, exactPayment.getChangeAmount(), 0.001);
    }

    @Test
    void cashPaymentRejectsNonPositiveOrInsufficientTender() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 22, 0);

        assertThrows(PaymentFailedException.class, () -> new CashPayment(0.0));
        assertThrows(PaymentFailedException.class, () -> new CashPayment(-20.0));

        CashPayment insufficient = new CashPayment(50.0);
        assertThrows(PaymentFailedException.class, () -> new Payment("P3", 100.0, insufficient, now));
    }

    @Test
    void creditCardPaymentMasksNumberAndProcessesAmount() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 22, 0);
        CreditCardPayment card = new CreditCardPayment("Bahaa", "1234567812345678");
        Payment cardPayment = new Payment("P4", 220.0, card, now);

        assertEquals("Bahaa", card.getCardHolderName());
        assertEquals("****-****-****-5678", card.getMaskedCardNumber());
        assertEquals("CREDIT_CARD", cardPayment.getMethodName());
        assertEquals(0.0, cardPayment.getChangeAmount(), 0.001);

        assertThrows(PaymentFailedException.class, () -> new CreditCardPayment("", "1234567812345678"));
        assertThrows(PaymentFailedException.class, () -> new CreditCardPayment("Bahaa", "1234"));
    }

    @Test
    void paymentValidatesIdStrategyAmountAndTimestamp() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 10, 22, 0);
        CashPayment cash = new CashPayment(100.0);

        assertThrows(PaymentFailedException.class, () -> new Payment("", 50.0, cash, now));
        assertThrows(PaymentFailedException.class, () -> new Payment("P5", 0.0, cash, now));
        assertThrows(PaymentFailedException.class, () -> new Payment("P6", 50.0, null, now));
        assertThrows(PaymentFailedException.class, () -> new Payment("P7", 50.0, cash, null));
    }
}