package org.tabletest.reporter.changes;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("The address of a changed table")
@Description("""
    A link to `what-changed.html#<address>` opens the page at that table. Another tool can make the
    link itself, because it knows the test that the table belongs to.
    """)
class TableIdTest {

    @DisplayName("Makes the address of a table from its test")
    @Description("""
        A Swift or Kotlin test can have spaces in its name. The variant tells apart the tables of one
        test that ran more than once, for example on two devices.
        """)
    @TableTest("""
        Scenario            | Test Class                 | Test Method    | Variant   | Address?
        A test of a class   | org.example.FareTest       | chargesAFare   |           | org.example.FareTest.chargesAFare
        A test in a class   | 'org.example.FareTest$Bus' | chargesAFare   |           | 'org.example.FareTest$Bus.chargesAFare'
        A name with spaces  | org.example.FareTest       | charges a fare |           | org.example.FareTest.charges-a-fare
        One of several runs | FareTests.Fares            | chargesAFare   | iPhone 17 | FareTests.Fares.chargesAFare.iPhone-17
        """)
    void makesTheAddressFromTheTest(String testClass, String testMethod, String variant, String address) {
        assertEquals(address, new TableId(testClass, testMethod, variant).address());
    }
}
