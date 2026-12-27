alter table interviews add column feedback_rating integer;
alter table interviews add column feedback_recommendation varchar(20);
alter table interviews add column feedback_comments varchar(2000);
alter table interviews add column feedback_at timestamp(6) with time zone;
