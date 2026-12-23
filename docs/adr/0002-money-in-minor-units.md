# ADR-0002: Money as integer minor units

## Status

Accepted

## Context

Maks stores, adds and compares amounts of money, and every result must be exact. Binary floating point types such as `double` cannot represent most decimal fractions, so `0.1 + 0.2` gives `0.30000000000000004`. Small errors like this add up and make balances wrong. The only currency is EUR, which has two decimal places.

## Decision

Amounts are stored as whole numbers of cents: `long` in Java and `BIGINT` in PostgreSQL. Columns that hold an amount end in `_minor`. Conversion to and from a decimal number happens only at the edges of the system.

## Consequences

- Addition, subtraction and comparison are exact and fast.
- Every place that shows or reads an amount has to convert it, and forgetting this is off by a factor of 100.
- A second currency with a different number of decimal places would need more work.
- Rejected: `double`, because it is not exact.
- Rejected: `BigDecimal` everywhere. It is exact, but the code is noisier and scale and rounding have to be handled at each step.
