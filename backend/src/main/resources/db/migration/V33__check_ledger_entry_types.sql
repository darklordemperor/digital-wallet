-- Reads all rows, but others can go on writing.
ALTER TABLE ledger.ledger_entries VALIDATE CONSTRAINT ledger_entries_type_direction_check;
