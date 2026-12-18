create table clinic (id integer primary key, revision bigint not null);
insert into clinic values (1,0);

create table patient (
 id bigint generated always as identity primary key,
 name varchar(120) not null,
 guardian varchar(120) not null,
 phone varchar(30) not null,
 prior boolean not null
);

create table bill (
 id bigint generated always as identity primary key,
 patient_id bigint not null references patient(id),
 kind varchar(15) not null check(kind in ('ANAMNESE','INDIVIDUAL','PACOTE')),
 method varchar(10) not null check(method in ('PIX','DINHEIRO','CARTAO')),
 amount integer not null check(amount > 0),
 paid_on date
);

create table visit (
 id bigint generated always as identity primary key,
 bill_id bigint not null references bill(id),
 ordinal integer not null check (ordinal between 1 and 4),
 starts timestamp without time zone not null,
 status varchar(15) not null check(status in ('AGENDADA','CONFIRMADA','REALIZADA','FALTOU','CANCELADA')),
 notes varchar(12000) not null default '',
 unique(bill_id, ordinal)
);
create index visit_time on visit(starts);
create index patient_bills on bill(patient_id);
