# Sorting tables in chat

Tap a column heading to sort ascending, again for descending, and a third time to restore the message order.
Choosing a different heading starts ascending. A horizontal drag scrolls the table.
Sorting is local to the displayed table. It changes neither the message nor the server.

Markdown supplies strings without column types. Homie compares trimmed cell source in these groups,
keeping the groups in this order even when descending. Equal values retain their original order.

1. Numbers use the app locale’s decimal separator and optional groups of three digits.
   For example, German `1.234,50 €` and US `$1,234.50` each mean 1234.50 in their respective locales.
   A currency symbol or USD, EUR, GBP, JPY, CHF, CAD, AUD, INR or CNY may precede or follow the number.
   Amounts compare by face value without exchange rates. Integers with leading zeros such as `007` stay text.
2. Dates use ISO `yyyy-MM-dd` or the locale’s short date format. Ambiguous dates follow the locale.
3. Other values, including invalid dates, inline Markdown and partial numbers, use locale text ordering.
4. Empty and missing cells always come last.
