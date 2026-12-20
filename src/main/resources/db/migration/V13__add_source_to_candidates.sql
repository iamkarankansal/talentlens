alter table candidates add column source varchar(20);

create index idx_candidates_source on candidates (source);
