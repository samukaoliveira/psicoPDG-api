alter table visit add column report varchar(12000) not null default '';

create table anamnesis (
 patient_id bigint primary key references patient(id) on delete cascade,
 hobbies varchar(4000) not null default '',
 socialization varchar(4000) not null default '',
 medical_procedure boolean,
 medical_procedure_details varchar(4000) not null default '',
 medication_use boolean,
 medication_details varchar(4000) not null default '',
 substance_use boolean,
 previous_therapy boolean,
 additional_problem boolean,
 additional_problem_details varchar(4000) not null default '',
 symptoms_onset varchar(4000) not null default '',
 triggering_factors varchar(4000) not null default '',
 clinical_progress varchar(4000) not null default '',
 family_history varchar(4000) not null default '',
 intrafamilial_dynamics varchar(4000) not null default '',
 sociofamilial_dynamics varchar(4000) not null default '',
 sociocultural_dynamics varchar(4000) not null default '',
 family_genogram varchar(4000) not null default '',
 childhood_history varchar(4000) not null default '',
 psychic_dynamics varchar(4000) not null default '',
 emotional_aspects varchar(4000) not null default ''
);
