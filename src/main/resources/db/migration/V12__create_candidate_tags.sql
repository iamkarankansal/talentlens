create table candidate_tags (
    candidate_id bigint not null,
    tag varchar(50) not null,
    constraint fk_candidate_tags_candidate foreign key (candidate_id) references candidates (id) on delete cascade
);

create index idx_candidate_tags_candidate on candidate_tags (candidate_id);
create index idx_candidate_tags_tag on candidate_tags (tag);
