package foodflow.ui;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import foodflow.domain.CustomerRegistry;
import foodflow.domain.OrderNumberGenerator;
import foodflow.domain.TestData;

class ConsoleUITest {

    @Test
    void fullSessionHandlesInvalidInputAndPlacesOrder_BR9() {
        String script = String.join("\n",
                "unknowncmd",
                "order",
                "register --name Ali Yılmaz --email ali@example.com --district Kadıköy --street Moda Cad. 5",
                "restaurants --cuisine Turkish",
                "menu R01",
                "add R01-01 2",
                "add R02-01 1",
                "order",
                "orders",
                "cart",
                "exit");

        BufferedReader in = new BufferedReader(new StringReader(script));
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8);

        ConsoleUI ui = new ConsoleUI(TestData.catalog(), new CustomerRegistry(),
                new OrderNumberGenerator(), in, out, false);
        ui.run();

        String output = buffer.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Error: Unknown command 'unknowncmd'"));
        assertTrue(output.contains("Error: Identify yourself first"));
        assertTrue(output.contains("Registered Ali Yılmaz <ali@example.com>."));
        assertTrue(output.contains("Error: Your cart has items from Kebapçı Mehmet."));
        assertTrue(output.contains("Order #1001  status: PLACED"));
        assertTrue(output.contains("305.00 TL"));
        assertTrue(output.contains("#1001  Kebapçı Mehmet"));
        assertTrue(output.contains("Your cart is empty."));
        assertTrue(output.contains("Goodbye."));
    }
}
