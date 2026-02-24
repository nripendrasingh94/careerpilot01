package com.careeragent.resume.service;

import com.careeragent.resume.entity.Resume;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

@Slf4j
@Service
public class AtsScoringService {

    // Keywords that ATS systems commonly look for
    private static final Set<String> ATS_KEYWORDS = Set.of(
            "experience", "skills", "education", "certifications", "achievements",
            "managed", "led", "developed", "implemented", "increased", "improved",
            "created", "designed", "analyzed", "coordinated", "delivered"
    );

    // Action verbs that improve resume quality
    private static final Set<String> ACTION_VERBS = Set.of(
            "achieved", "improved", "trained", "maintained", "managed",
            "created", "implemented", "developed", "reduced", "increased",
            "researched", "analyzed", "coordinated", "designed", "delivered",
            "negotiated", "presented", "solved", "streamlined", "supervised"
    );

    public int calculateAtsScore(Resume.ParsedResumeData parsedData, String rawText) {
        if (parsedData == null || rawText == null || rawText.isEmpty()) {
            return 0;
        }

        int score = 0;
        String lowerText = rawText.toLowerCase();

        // 1. Contact Information (15 points)
        score += calculateContactScore(parsedData);

        // 2. Summary/Objective (10 points)
        score += calculateSummaryScore(parsedData);

        // 3. Experience Section (25 points)
        score += calculateExperienceScore(parsedData, lowerText);

        // 4. Skills Section (20 points)
        score += calculateSkillsScore(parsedData, lowerText);

        // 5. Education Section (15 points)
        score += calculateEducationScore(parsedData);

        // 6. Formatting & Keywords (15 points)
        score += calculateFormattingScore(rawText, lowerText);

        return Math.min(100, Math.max(0, score));
    }

    private int calculateContactScore(Resume.ParsedResumeData parsedData) {
        int score = 0;
        if (parsedData.getFullName() != null && !parsedData.getFullName().isEmpty()) score += 5;
        if (parsedData.getEmail() != null && parsedData.getEmail().contains("@")) score += 5;
        if (parsedData.getPhone() != null && !parsedData.getPhone().isEmpty()) score += 5;
        return score;
    }

    private int calculateSummaryScore(Resume.ParsedResumeData parsedData) {
        if (parsedData.getSummary() == null || parsedData.getSummary().isEmpty()) {
            return 0;
        }
        int length = parsedData.getSummary().length();
        if (length >= 100 && length <= 500) return 10;
        if (length > 50) return 5;
        return 2;
    }

    private int calculateExperienceScore(Resume.ParsedResumeData parsedData, String lowerText) {
        int score = 0;
        
        List<Resume.Experience> experiences = parsedData.getExperiences();
        if (experiences == null || experiences.isEmpty()) {
            return 0;
        }

        // Points for having experience entries
        score += Math.min(10, experiences.size() * 2);

        // Check for action verbs and metrics
        for (Resume.Experience exp : experiences) {
            if (exp.getDescription() != null) {
                String desc = exp.getDescription().toLowerCase();
                long actionVerbCount = ACTION_VERBS.stream().filter(desc::contains).count();
                score += (int) Math.min(5, actionVerbCount);

                // Check for quantifiable achievements (numbers, percentages)
                if (desc.matches(".*\\d+%.*") || desc.matches(".*\\$\\d+.*") || desc.matches(".*\\d+\\s*(million|billion|thousand).*")) {
                    score += 3;
                }
            }
            
            // Points for having dates
            if (exp.getStartDate() != null && !exp.getStartDate().isEmpty()) {
                score += 2;
            }
        }

        return Math.min(25, score);
    }

    private int calculateSkillsScore(Resume.ParsedResumeData parsedData, String lowerText) {
        List<String> skills = parsedData.getSkills();
        if (skills == null || skills.isEmpty()) {
            return 0;
        }

        int score = Math.min(15, skills.size() * 2);

        // Bonus for technical skills (common programming languages, tools)
        Set<String> technicalSkills = Set.of(
            "java", "python", "javascript", "react", "angular", "spring", 
            "docker", "kubernetes", "aws", "azure", "sql", "nosql"
        );
        
        long techSkillCount = skills.stream()
            .map(String::toLowerCase)
            .filter(technicalSkills::contains)
            .count();
        
        score += (int) Math.min(5, techSkillCount);

        return Math.min(20, score);
    }

    private int calculateEducationScore(Resume.ParsedResumeData parsedData) {
        List<Resume.Education> education = parsedData.getEducation();
        if (education == null || education.isEmpty()) {
            return 0;
        }

        int score = Math.min(10, education.size() * 5);

        // Bonus for degrees
        for (Resume.Education edu : education) {
            if (edu.getDegree() != null) {
                String degree = edu.getDegree().toLowerCase();
                if (degree.contains("master") || degree.contains("mba")) score += 3;
                else if (degree.contains("bachelor") || degree.contains("bs") || degree.contains("ba")) score += 2;
                else if (degree.contains("phd") || degree.contains("doctorate")) score += 4;
            }
        }

        return Math.min(15, score);
    }

    private int calculateFormattingScore(String rawText, String lowerText) {
        int score = 0;

        // Check for section headers
        if (lowerText.contains("experience") || lowerText.contains("work history")) score += 3;
        if (lowerText.contains("education")) score += 3;
        if (lowerText.contains("skills")) score += 3;

        // Check for ATS keywords
        long keywordCount = ATS_KEYWORDS.stream().filter(lowerText::contains).count();
        score += (int) Math.min(6, keywordCount);

        // Penalize very long resumes (over 2 pages worth)
        int wordCount = rawText.split("\\s+").length;
        if (wordCount > 1000) {
            score -= 2;
        }

        return Math.max(0, Math.min(15, score));
    }

    public List<String> getImprovementSuggestions(Resume.ParsedResumeData parsedData, String rawText) {
        List<String> suggestions = new ArrayList<>();

        if (parsedData == null) {
            suggestions.add("Unable to parse resume. Please ensure your resume is in a standard format.");
            return suggestions;
        }

        // Contact info check
        if (parsedData.getEmail() == null || parsedData.getEmail().isEmpty()) {
            suggestions.add("Add an email address to your resume.");
        }
        if (parsedData.getPhone() == null || parsedData.getPhone().isEmpty()) {
            suggestions.add("Add a phone number to your resume.");
        }

        // Summary check
        if (parsedData.getSummary() == null || parsedData.getSummary().isEmpty()) {
            suggestions.add("Add a professional summary section (2-4 sentences) highlighting your key qualifications.");
        } else if (parsedData.getSummary().length() < 50) {
            suggestions.add("Expand your professional summary to at least 2-3 sentences.");
        }

        // Experience check
        if (parsedData.getExperiences() == null || parsedData.getExperiences().isEmpty()) {
            suggestions.add("Add detailed work experience with achievements and responsibilities.");
        } else {
            boolean hasMetrics = parsedData.getExperiences().stream()
                .anyMatch(exp -> exp.getDescription() != null && 
                    exp.getDescription().matches(".*\\d+%.*|.*\\$\\d+.*"));
            if (!hasMetrics) {
                suggestions.add("Quantify your achievements with numbers, percentages, or dollar amounts.");
            }
        }

        // Skills check
        if (parsedData.getSkills() == null || parsedData.getSkills().isEmpty()) {
            suggestions.add("Add a dedicated skills section with relevant technical and soft skills.");
        } else if (parsedData.getSkills().size() < 5) {
            suggestions.add("Expand your skills section - aim for at least 8-12 relevant skills.");
        }

        // Education check
        if (parsedData.getEducation() == null || parsedData.getEducation().isEmpty()) {
            suggestions.add("Add your educational background including degrees and institutions.");
        }

        // Action verbs check
        if (rawText != null) {
            String lowerText = rawText.toLowerCase();
            long actionVerbCount = ACTION_VERBS.stream().filter(lowerText::contains).count();
            if (actionVerbCount < 3) {
                suggestions.add("Use more action verbs (e.g., achieved, implemented, developed) to describe your accomplishments.");
            }
        }

        return suggestions;
    }
}
