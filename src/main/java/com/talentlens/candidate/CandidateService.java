package com.talentlens.candidate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import com.talentlens.common.BadRequestException;
import com.talentlens.common.ConflictException;
import com.talentlens.common.LikePattern;
import com.talentlens.common.PageResponse;
import com.talentlens.common.ResourceNotFoundException;
import com.talentlens.config.CacheConfig;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CandidateService {

    /** The most candidates a CSV export returns. */
    public static final int MAX_EXPORT_ROWS = 5000;

    private static final int MAX_TEXT_LENGTH = 255;
    private static final int MAX_SKILLS = 100;
    private static final int MAX_RESUME_LENGTH = 50000;
    private static final int MAX_RESUME_QUERY_WORDS = 20;
    private static final int MAX_TAGS = 20;
    private static final int MAX_TAG_LENGTH = 50;
    /** The most matches a duplicate check returns. */
    private static final int MAX_DUPLICATES = 50;
    /** Characters a stored phone number may hold besides its digits. */
    private static final List<String> PHONE_SEPARATORS = List.of(" ", "(", ")", ".", "-", "+");
    /** Parsed experience above this is a parsing mistake rather than a career. */
    private static final double MAX_EXPERIENCE_YEARS = 60.0;

    private final CandidateRepository repository;

    public CandidateService(CandidateRepository repository) {
        this.repository = repository;
    }

    public CandidateResponse create(CandidateRequest request) {
        String email = normalize(request.email());
        if (repository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("A candidate with email " + email + " already exists");
        }
        Candidate candidate = new Candidate();
        apply(candidate, request, email);
        return CandidateResponse.from(repository.save(candidate));
    }

    /**
     * Lists candidates matching the search text, holding every given skill and every given tag (ignoring
     * case), with at least the given parsed years of experience and, when given, from the given source.
     * Every word of the resume query must appear in the resume text as a whole word, ignoring case.
     * Blank skills and tags, a null minimum, a null source and a resume query without words are ignored.
     */
    @Transactional(readOnly = true)
    public PageResponse<CandidateResponse> findAll(String search, List<String> skills, List<String> tags,
                                                   Double minExperience, CandidateSource source,
                                                   String resumeQuery, Pageable pageable) {
        Specification<Candidate> spec = filters(search, skills, tags, minExperience, source, resumeQuery);
        return PageResponse.from(repository.findAll(spec, pageable), CandidateResponse::from);
    }

    /**
     * Lists every candidate matching the same filters as {@link #findAll}, in the given order, up to
     * {@link #MAX_EXPORT_ROWS} candidates.
     */
    @Transactional(readOnly = true)
    public List<CandidateResponse> findAllForExport(String search, List<String> skills, List<String> tags,
                                                    Double minExperience, CandidateSource source,
                                                    String resumeQuery, Sort sort) {
        Specification<Candidate> spec = filters(search, skills, tags, minExperience, source, resumeQuery);
        return repository.findAll(spec, PageRequest.of(0, MAX_EXPORT_ROWS, sort)).stream()
                .map(CandidateResponse::from)
                .toList();
    }

    /**
     * Finds existing candidates that look like the same person: the same email ignoring case, or a phone
     * number with the same digits once spaces, brackets, dots, dashes and a leading plus are ignored. At
     * least one of the two must be given; a phone without digits is refused. Matches come back oldest first.
     */
    @Transactional(readOnly = true)
    public List<CandidateResponse> findDuplicates(String email, String phone) {
        String normalizedEmail = email == null || email.isBlank() ? null : normalize(email);
        String digits = phone == null || phone.isBlank() ? null : phoneDigits(phone);
        if (normalizedEmail == null && digits == null) {
            throw new BadRequestException("email or phone is required");
        }
        if (digits != null && digits.isEmpty()) {
            throw new BadRequestException("phone must contain digits");
        }
        Specification<Candidate> spec = (root, query, cb) -> {
            List<Predicate> matches = new ArrayList<>();
            if (normalizedEmail != null) {
                matches.add(cb.equal(cb.lower(root.<String>get("email")), normalizedEmail));
            }
            if (digits != null) {
                Expression<String> stored = root.<String>get("phone");
                for (String separator : PHONE_SEPARATORS) {
                    stored = cb.function("replace", String.class, stored, cb.literal(separator), cb.literal(""));
                }
                matches.add(cb.and(cb.isNotNull(root.get("phone")), cb.equal(stored, digits)));
            }
            return cb.or(matches.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, PageRequest.of(0, MAX_DUPLICATES, Sort.by("id"))).stream()
                .map(CandidateResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CandidateResponse findById(Long id) {
        return CandidateResponse.from(getOrThrow(id));
    }

    @CacheEvict(cacheNames = {CacheConfig.CANDIDATE_RANKINGS, CacheConfig.MATCH_EXPLANATIONS}, allEntries = true)
    public CandidateResponse update(Long id, CandidateRequest request) {
        Candidate candidate = getOrThrow(id);
        String email = normalize(request.email());
        if (repository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new ConflictException("A candidate with email " + email + " already exists");
        }
        apply(candidate, request, email);
        return CandidateResponse.from(candidate);
    }

    @CacheEvict(cacheNames = {CacheConfig.CANDIDATE_RANKINGS, CacheConfig.MATCH_EXPLANATIONS}, allEntries = true)
    public void delete(Long id) {
        repository.delete(getOrThrow(id));
    }

    /**
     * Replaces the candidate's resume text, clearing a profile parsed from the previous resume.
     */
    @CacheEvict(cacheNames = {CacheConfig.CANDIDATE_RANKINGS, CacheConfig.MATCH_EXPLANATIONS}, allEntries = true)
    public CandidateResponse replaceResume(Long id, String resumeText) {
        Candidate candidate = getOrThrow(id);
        if (resumeText.length() > MAX_RESUME_LENGTH) {
            throw new BadRequestException("The resume text is longer than " + MAX_RESUME_LENGTH + " characters");
        }
        if (!resumeText.equals(candidate.getResumeText())) {
            candidate.clearProfile();
        }
        candidate.setResumeText(resumeText);
        return CandidateResponse.from(candidate);
    }

    /**
     * Stores a parsed resume profile on the candidate, replacing any earlier one.
     * Skills are trimmed and de-duplicated ignoring case; values that do not fit the schema are cut down.
     */
    @CacheEvict(cacheNames = {CacheConfig.CANDIDATE_RANKINGS, CacheConfig.MATCH_EXPLANATIONS}, allEntries = true)
    public CandidateResponse updateProfile(Long id, String headline, Double experienceYears, List<String> skills) {
        Candidate candidate = getOrThrow(id);
        candidate.setProfile(clean(headline), validYears(experienceYears), cleanSkills(skills), Instant.now());
        return CandidateResponse.from(candidate);
    }

    @Transactional(readOnly = true)
    public List<String> findTags(Long id) {
        return List.copyOf(getOrThrow(id).getTags());
    }

    /**
     * Adds a tag to the candidate. Tags are trimmed and lower-cased; adding one the candidate already has
     * changes nothing.
     */
    public List<String> addTag(Long id, String tag) {
        Candidate candidate = getOrThrow(id);
        String value = normalizeTag(tag);
        if (!candidate.getTags().contains(value)) {
            if (candidate.getTags().size() >= MAX_TAGS) {
                throw new BadRequestException("A candidate can have at most " + MAX_TAGS + " tags");
            }
            candidate.getTags().add(value);
        }
        return List.copyOf(candidate.getTags());
    }

    /**
     * Removes a tag from the candidate, matching it the same way it was stored. Removing a tag the candidate
     * does not have changes nothing.
     */
    public void removeTag(Long id, String tag) {
        Candidate candidate = getOrThrow(id);
        candidate.getTags().remove(normalizeTag(tag));
    }

    public Candidate getOrThrow(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Candidate", id));
    }

    private Specification<Candidate> filters(String search, List<String> skills, List<String> tags,
                                             Double minExperience, CandidateSource source, String resumeQuery) {
        if (minExperience != null && (minExperience.isNaN() || minExperience.isInfinite() || minExperience < 0)) {
            throw new BadRequestException("minExperience must be 0 or greater");
        }
        Set<String> resumeWords = ResumeWords.of(resumeQuery);
        if (resumeWords.size() > MAX_RESUME_QUERY_WORDS) {
            throw new BadRequestException("resumeQuery must have at most " + MAX_RESUME_QUERY_WORDS + " words");
        }
        Specification<Candidate> spec = matching(search).and(withExperience(minExperience))
                .and(fromSource(source));
        for (String skill : normalizedValues(skills)) {
            spec = spec.and(withSkill(skill));
        }
        for (String tag : normalizedValues(tags)) {
            spec = spec.and(withTag(tag));
        }
        for (String word : resumeWords) {
            spec = spec.and(withResumeWord(word));
        }
        return spec;
    }

    private Specification<Candidate> matching(String search) {
        return (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String pattern = LikePattern.contains(search);
            return cb.or(
                    cb.like(cb.lower(root.get("fullName")), pattern, LikePattern.ESCAPE),
                    cb.like(cb.lower(root.get("email")), pattern, LikePattern.ESCAPE));
        };
    }

    private static Specification<Candidate> withExperience(Double minExperience) {
        return (root, query, cb) -> minExperience == null
                ? cb.conjunction()
                : cb.greaterThanOrEqualTo(root.<Double>get("experienceYears"), minExperience);
    }

    private static Specification<Candidate> fromSource(CandidateSource source) {
        return (root, query, cb) -> source == null
                ? cb.conjunction()
                : cb.equal(root.get("source"), source);
    }

    private static Specification<Candidate> withSkill(String skill) {
        return (root, query, cb) -> {
            Subquery<Long> owners = query.subquery(Long.class);
            Root<Candidate> candidate = owners.from(Candidate.class);
            Join<Candidate, String> skills = candidate.join("skills");
            owners.select(candidate.<Long>get("id"))
                    .where(cb.equal(candidate.get("id"), root.get("id")),
                            cb.equal(cb.lower(skills), skill));
            return cb.exists(owners);
        };
    }

    /**
     * Keeps candidates carrying the tag. Tags are stored trimmed and lower-cased, so the given (already
     * normalized) tag is compared as is.
     */
    private static Specification<Candidate> withTag(String tag) {
        return (root, query, cb) -> {
            Subquery<Long> owners = query.subquery(Long.class);
            Root<Candidate> candidate = owners.from(Candidate.class);
            Join<Candidate, String> tags = candidate.join("tags");
            owners.select(candidate.<Long>get("id"))
                    .where(cb.equal(candidate.get("id"), root.get("id")),
                            cb.equal(tags, tag));
            return cb.exists(owners);
        };
    }

    /**
     * Keeps candidates whose resume holds the word. Separators in the text are turned into spaces and the
     * text is padded with one on each side, so "java" is found at either end but not inside "javascript".
     */
    private static Specification<Candidate> withResumeWord(String word) {
        return (root, query, cb) -> {
            Expression<String> text = cb.function("translate", String.class,
                    cb.lower(root.<String>get("resumeText")),
                    cb.literal(ResumeWords.SEPARATORS), cb.literal(ResumeWords.BLANKS));
            return cb.like(cb.concat(cb.concat(" ", text), " "), "% " + word + " %");
        };
    }

    private static Set<String> normalizedValues(List<String> values) {
        Set<String> result = new LinkedHashSet<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    result.add(value.trim().toLowerCase());
                }
            }
        }
        return result;
    }

    private void apply(Candidate candidate, CandidateRequest request, String email) {
        candidate.setFullName(request.fullName().trim());
        candidate.setEmail(email);
        candidate.setPhone(request.phone());
        candidate.setSource(request.source());
        if (!Objects.equals(candidate.getResumeText(), request.resumeText())) {
            // A profile parsed from the old resume no longer describes the candidate.
            candidate.clearProfile();
        }
        candidate.setResumeText(request.resumeText());
    }

    private static String clean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_TEXT_LENGTH ? trimmed.substring(0, MAX_TEXT_LENGTH) : trimmed;
    }

    private static Double validYears(Double years) {
        if (years == null || years.isNaN() || years.isInfinite() || years < 0 || years > MAX_EXPERIENCE_YEARS) {
            return null;
        }
        return years;
    }

    private static List<String> cleanSkills(List<String> skills) {
        if (skills == null) {
            return List.of();
        }
        Set<String> seen = new LinkedHashSet<>();
        List<String> result = new ArrayList<>();
        for (String skill : skills) {
            String value = clean(skill);
            if (value != null && result.size() < MAX_SKILLS && seen.add(value.toLowerCase())) {
                result.add(value);
            }
        }
        return result;
    }

    private static String normalizeTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new BadRequestException("tag is required");
        }
        String value = tag.trim().toLowerCase();
        if (value.length() > MAX_TAG_LENGTH) {
            throw new BadRequestException("tag must be at most " + MAX_TAG_LENGTH + " characters");
        }
        return value;
    }

    /**
     * Keeps only the digits of a phone number, so "+91 (98) 765-43210" and "919876543210" compare equal.
     */
    static String phoneDigits(String phone) {
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < phone.length(); i++) {
            char c = phone.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        return digits.toString();
    }

    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
