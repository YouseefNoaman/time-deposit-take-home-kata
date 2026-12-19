insert into "timeDeposits" ("id", "planType", "openedDate", "lastInterestAppliedDate", "balance") values
  (1, 'basic',   '2026-06-01', null,         10000.00),
  (2, 'student', '2026-10-01', null,          5000.00),
  (3, 'premium', '2026-09-01', null,         20000.00),
  (4, 'student', '2025-01-15', '2026-01-15',  3000.00),
  (5, 'premium', '2026-11-14', null,          8000.00),
  (6, 'gold',    '2026-06-01', null,          1000.00);

insert into "withdrawals" ("id", "timeDepositId", "amount", "date") values
  (1, 1, 500.00, '2026-07-10'),
  (2, 1, 250.50, '2026-09-05'),
  (3, 2, 100.00, '2026-11-20');
