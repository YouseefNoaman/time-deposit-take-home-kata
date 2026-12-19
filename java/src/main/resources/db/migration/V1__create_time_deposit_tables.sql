create table "timeDeposits" (
  "id" integer primary key,
  "planType" varchar(50) not null,
  "openedDate" date not null,
  "lastInterestAppliedDate" date,
  "balance" numeric(15,2) not null
);

create table "withdrawals" (
  "id" integer primary key,
  "timeDepositId" integer not null references "timeDeposits" ("id"),
  "amount" numeric(15,2) not null,
  "date" date not null
);

create index "withdrawals_timeDepositId_idx" on "withdrawals" ("timeDepositId");
