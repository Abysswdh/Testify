package com.example.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A multiple-choice quiz question with one correct answer and distractor options.
 */
public class MultipleChoiceQuestion extends StudyItem {

    private final List<String> distractors;

    public MultipleChoiceQuestion(String prompt, String answer, List<String> distractors) {
        super(prompt, answer);
        this.distractors = distractors == null ? List.of() : List.copyOf(distractors);
    }

    @Override
    public Type getType() {
        return Type.MCQ;
    }

    public List<String> getDistractors() {
        return distractors;
    }

    /**
     * Returns all answer options (correct answer plus distractors) in shuffled order.
     */
    public List<String> getShuffledOptions() {
        List<String> options = new ArrayList<>();
        options.add(getAnswer());
        options.addAll(distractors);
        Collections.shuffle(options);
        return options;
    }

    @Override
    public String formatDetails() {
        if (distractors.isEmpty()) {
            return super.formatDetails();
        }
        return super.formatDetails() + "  ·  Wrong: " + String.join(", ", distractors);
    }
}
