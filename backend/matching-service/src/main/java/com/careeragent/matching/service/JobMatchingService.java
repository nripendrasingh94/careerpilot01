package com.careeragent.matching.service;

import com.careeragent.common.exception.CareerAgentException;
import com.careeragent.matching.client.OpenAiMatchingClient;
import com.careeragent.matching.entity.Job;
import com.careeragent.matching.entity.JobEmbedding;
import com.careeragent.matching.entity.JobMatch;
import com.careeragent.matching.repository.JobEmbeddingRepository;
import com.careeragent.matching.repository.JobMatchRepository;
import com.careeragent.matching.repository.JobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobMatchingService {

    private final JobRepository jobRepository;
    private final JobMatchRepository jobMatchRepository;
    private final JobEmbeddingRepository jobEmbeddingRepository;
    private final OpenAiMatchingClient openAiClient;

    private static final double SIMILARITY_THRESHOLD = 0.65;
    private static final int MIN_RECOMMENDATION_SCORE = 70;

    @Transactional
    public JobMatch calculateMatch(UUID jobId, UUID resumeId, UUID userId, UUID tenantId,
                                   List<String> resumeSkills, Integer resumeYearsExp,
                                   String resumeLocation, float[] resumeEmbedding) {
        
        Job job = jobRepository.findById(jobId)
                .orElseThrow(() -> new CareerAgentException("Job not found", HttpStatus.NOT_FOUND));

        Optional<JobMatch> existingMatch = jobMatchRepository.findByJobIdAndResumeIdAndTenantId(jobId, resumeId, tenantId);
        if (existingMatch.isPresent()) {
            return existingMatch.get();
        }

        float[] jobEmbedding = getOrCreateJobEmbedding(job, userId, tenantId);

        int skillScore = calculateSkillMatchScore(job, resumeSkills);
        int experienceScore = calculateExperienceMatchScore(job, resumeYearsExp);
        int locationScore = calculateLocationMatchScore(job, resumeLocation);
        int salaryScore = calculateSalaryMatchScore(job, resumeYearsExp);
        int similarityScore = calculateSimilarityScore(resumeEmbedding, jobEmbedding);

        int overallScore = calculateWeightedScore(skillScore, experienceScore, locationScore, salaryScore, similarityScore);

        JobMatch.MatchDetails details = new JobMatch.MatchDetails();
        details.setSkillSimilarity((double) skillScore / 100);
        details.setExperienceGap(calculateExperienceGap(job, resumeYearsExp));
        details.setLocationMatch((double) locationScore / 100);
        details.setSalaryFit((double) salaryScore / 100);
        details.setMatchedSkills(findMatchedSkills(job, resumeSkills));
        details.setMissingSkills(findMissingSkills(job, resumeSkills));
        details.setAnalysis(generateMatchAnalysis(overallScore, skillScore, experienceScore, locationScore, salaryScore));

        JobMatch match = new JobMatch();
        match.setTenantId(tenantId);
        match.setUserId(userId);
        match.setResumeId(resumeId);
        match.setJobId(jobId);
        match.setMatchScore(overallScore);
        match.setRecommendation(overallScore >= MIN_RECOMMENDATION_SCORE);
        match.setSkillMatchScore(skillScore);
        match.setExperienceMatchScore(experienceScore);
        match.setLocationMatchScore(locationScore);
        match.setSalaryMatchScore(salaryScore);
        match.setMatchDetails(details);

        return jobMatchRepository.save(match);
    }

    private float[] getOrCreateJobEmbedding(Job job, UUID userId, UUID tenantId) {
        Optional<JobEmbedding> existing = jobEmbeddingRepository.findByJobId(job.getId());
        if (existing.isPresent()) {
            return existing.get().getEmbedding();
        }

        StringBuilder embeddingText = new StringBuilder();
        embeddingText.append(job.getTitle()).append(" ");
        embeddingText.append(job.getDescription()).append(" ");
        if (job.getRequirements() != null && job.getRequirements().getRequiredSkills() != null) {
            embeddingText.append(String.join(" ", job.getRequirements().getRequiredSkills()));
        }

        final float[][] embeddingHolder = new float[1][];
        openAiClient.generateJobEmbedding(embeddingText.toString(), job.getId(), (success, embedding) -> {
            if (success && embedding != null) {
                JobEmbedding jobEmbedding = new JobEmbedding();
                jobEmbedding.setTenantId(tenantId);
                jobEmbedding.setJobId(job.getId());
                jobEmbedding.setUserId(userId);
                jobEmbedding.setEmbedding(embedding);
                jobEmbedding.setModel("text-embedding-3-large");
                jobEmbeddingRepository.save(jobEmbedding);
                embeddingHolder[0] = embedding;
            }
        }).block();

        return embeddingHolder[0] != null ? embeddingHolder[0] : new float[1536];
    }

    private int calculateSkillMatchScore(Job job, List<String> resumeSkills) {
        if (job.getRequirements() == null || job.getRequirements().getRequiredSkills() == null) {
            return 50;
        }

        Set<String> requiredSkills = new HashSet<>(job.getRequirements().getRequiredSkills());
        if (requiredSkills.isEmpty()) return 50;

        Set<String> resumeSkillsLower = resumeSkills.stream()
                .map(String::toLowerCase)
                .collect(java.util.stream.Collectors.toSet());

        long matchedCount = requiredSkills.stream()
                .map(String::toLowerCase)
                .filter(skill -> resumeSkillsLower.stream().anyMatch(resumeSkill -> resumeSkill.contains(skill) || skill.contains(resumeSkill)))
                .count();

        return (int) Math.min(100, (matchedCount * 100.0) / requiredSkills.size());
    }

    private int calculateExperienceMatchScore(Job job, Integer resumeYearsExp) {
        if (resumeYearsExp == null) return 50;
        if (job.getRequirements() == null) return 50;

        Integer minYears = job.getRequirements().getMinYearsExperience();
        Integer maxYears = job.getRequirements().getMaxYearsExperience();

        if (minYears == null && maxYears == null) return 80;

        if (minYears != null && resumeYearsExp < minYears) {
            int gap = minYears - resumeYearsExp;
            return Math.max(0, 70 - (gap * 15));
        }

        if (maxYears != null && resumeYearsExp > maxYears) {
            int excess = resumeYearsExp - maxYears;
            return Math.max(50, 90 - (excess * 5));
        }

        return 95;
    }

    private int calculateLocationMatchScore(Job job, String resumeLocation) {
        if (resumeLocation == null || job.getLocation() == null) return 70;

        String jobLoc = job.getLocation().toLowerCase();
        String resumeLoc = resumeLocation.toLowerCase();

        if (jobLoc.equals(resumeLoc) || jobLoc.contains(resumeLoc) || resumeLoc.contains(jobLoc)) {
            return 100;
        }

        if (job.getRemoteType() == Job.RemoteType.REMOTE) {
            return 90;
        }

        if (job.getRemoteType() == Job.RemoteType.HYBRID) {
            return 75;
        }

        return 40;
    }

    private int calculateSalaryMatchScore(Job job, Integer resumeYearsExp) {
        if (job.getSalaryMin() == null && job.getSalaryMax() == null) {
            return 70;
        }

        int estimatedSalary = resumeYearsExp != null ? resumeYearsExp * 10000 + 50000 : 70000;

        if (job.getSalaryMin() != null && estimatedSalary < job.getSalaryMin()) {
            return 60;
        }

        if (job.getSalaryMax() != null && estimatedSalary > job.getSalaryMax()) {
            return 70;
        }

        return 90;
    }

    private int calculateSimilarityScore(float[] resumeEmbedding, float[] jobEmbedding) {
        if (resumeEmbedding == null || jobEmbedding == null || resumeEmbedding.length != jobEmbedding.length) {
            return 50;
        }

        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        for (int i = 0; i < resumeEmbedding.length; i++) {
            dotProduct += resumeEmbedding[i] * jobEmbedding[i];
            normA += Math.pow(resumeEmbedding[i], 2);
            normB += Math.pow(jobEmbedding[i], 2);
        }

        double cosineSimilarity = dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
        return (int) (cosineSimilarity * 100);
    }

    private int calculateWeightedScore(int skillScore, int experienceScore, int locationScore, int salaryScore, int similarityScore) {
        return (int) Math.round(
            skillScore * 0.30 +
            experienceScore * 0.20 +
            locationScore * 0.15 +
            salaryScore * 0.10 +
            similarityScore * 0.25
        );
    }

    private double calculateExperienceGap(Job job, Integer resumeYearsExp) {
        if (resumeYearsExp == null || job.getRequirements() == null || job.getRequirements().getMinYearsExperience() == null) {
            return 0.0;
        }
        return Math.max(0, job.getRequirements().getMinYearsExperience() - resumeYearsExp);
    }

    private String[] findMatchedSkills(Job job, List<String> resumeSkills) {
        if (job.getRequirements() == null || job.getRequirements().getRequiredSkills() == null) {
            return new String[0];
        }

        Set<String> requiredSkills = new HashSet<>(job.getRequirements().getRequiredSkills());
        Set<String> resumeSkillsLower = resumeSkills.stream()
                .map(String::toLowerCase)
                .collect(java.util.stream.Collectors.toSet());

        return requiredSkills.stream()
                .map(String::toLowerCase)
                .filter(skill -> resumeSkillsLower.stream().anyMatch(resumeSkill -> resumeSkill.contains(skill) || skill.contains(resumeSkill)))
                .toArray(String[]::new);
    }

    private String[] findMissingSkills(Job job, List<String> resumeSkills) {
        if (job.getRequirements() == null || job.getRequirements().getRequiredSkills() == null) {
            return new String[0];
        }

        Set<String> requiredSkills = new HashSet<>(job.getRequirements().getRequiredSkills());
        Set<String> resumeSkillsLower = resumeSkills.stream()
                .map(String::toLowerCase)
                .collect(java.util.stream.Collectors.toSet());

        return requiredSkills.stream()
                .map(String::toLowerCase)
                .filter(skill -> resumeSkillsLower.stream().noneMatch(resumeSkill -> resumeSkill.contains(skill) || skill.contains(resumeSkill)))
                .toArray(String[]::new);
    }

    private String generateMatchAnalysis(int overallScore, int skillScore, int experienceScore, int locationScore, int salaryScore) {
        StringBuilder analysis = new StringBuilder();
        
        if (overallScore >= 85) {
            analysis.append("Excellent match. Your profile strongly aligns with this position. ");
        } else if (overallScore >= 70) {
            analysis.append("Good match. You meet most of the key requirements. ");
        } else if (overallScore >= 50) {
            analysis.append("Moderate match. You meet some requirements but there are gaps. ");
        } else {
            analysis.append("Weak match. Consider gaining more relevant experience or skills. ");
        }

        if (skillScore >= 80) {
            analysis.append("Your skills align well with the role. ");
        } else if (skillScore < 50) {
            analysis.append("Consider developing more relevant skills. ");
        }

        if (experienceScore >= 80) {
            analysis.append("Your experience level is appropriate. ");
        } else if (experienceScore < 60) {
            analysis.append("You may need more experience for this role. ");
        }

        return analysis.toString();
    }
}
