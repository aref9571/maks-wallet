# ADR-0003: Double-entry ledger with a cached balance column

## Status

Accepted

## Context

A balance column alone says how much an account holds, but not how it got there, and a wrong value cannot be detected. Computing every balance from the history gets slower as the history grows. Concurrent transfers from one account also need a single row to lock.

## Decision

Every movement of money is one journal entry whose ledger entries add up to zero. Money that enters from outside comes from a system account, `TOP_UP_FUNDING`, which is allowed to be negative. Each account also keeps its balance in `accounts.balance_minor`, updated in the same database transaction as the ledger entries.

## Consequences

- The ledger is a complete history that can be checked.
- Reading a balance stays fast, and there is one row to lock during a transfer.
- The same fact is stored twice. The two must always agree, so they change only together in one transaction, and tests must compare the balance with the sum of the entries.
- The database rejects a negative balance on a customer account, in addition to the check in the code.
- The ledger tables and the code that writes them are still to be built.
- Rejected: a balance column only, because there is no history.
- Rejected: a ledger only, because sums get slow and there is nothing to lock.
