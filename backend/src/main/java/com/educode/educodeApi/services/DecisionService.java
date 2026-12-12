package com.educode.educodeApi.services;

import com.educode.educodeApi.exceptions.BadRequestError;
import com.educode.educodeApi.exceptions.NotFoundError;
import com.educode.educodeApi.models.Decision;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.repositories.DecisionRepository;
import com.educode.educodeApi.repositories.HomeworkRepository;
import com.educode.educodeApi.repositories.UserRepository;
import com.educode.educodeApi.services.base.BaseEntityService;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
public class DecisionService implements BaseEntityService<Decision, Long> {
    private final DecisionRepository decisionRepository;
    private final HomeworkRepository homeworkRepository;
    private final UserRepository userRepository;
    private final LazyInitializerService lazyInitializerService;

    public DecisionService(DecisionRepository decisionRepository, HomeworkRepository homeworkRepository,
                           UserRepository userRepository, LazyInitializerService lazyInitializerService) {
        this.decisionRepository = decisionRepository;
        this.homeworkRepository = homeworkRepository;
        this.userRepository = userRepository;
        this.lazyInitializerService = lazyInitializerService;
    }

    @Transactional
    public Decision start(Decision submission, Long homeworkId) {
        if (homeworkId != null) {
            Homework current = homeworkRepository.lockById(homeworkId).orElseThrow(NotFoundError::new);
            if (!Objects.equals(current.getPuzzleId(), submission.getPuzzle().getId()) || current.isDeadlinePassed()) {
                throw new BadRequestError("Домашнє завдання змінилося або строк його здачі минув");
            }
            if (homeworkRepository.existsSubmissionByHomeworkAndUser(homeworkId, submission.getUser().getId())) {
                throw new BadRequestError("Ви не можете знову відправити цю задачу в це домашнє завдання");
            }
            submission.setHomework(current);
        }
        return decisionRepository.save(submission);
    }

    @Transactional
    public RatingChange finish(Decision submission, boolean correct, float score) {
        Long userId = submission.getUser().getId();
        var user = userRepository.lockById(userId).orElseThrow(NotFoundError::new);
        int rating = Objects.requireNonNullElse(user.getRating(), 0);
        Decision current = decisionRepository.findById(submission.getId()).orElseThrow(NotFoundError::new);
        if (current.isFinished()) {
            return new RatingChange(0, rating);
        }
        Float bestScore = decisionRepository.bestFinishedScore(userId, submission.getPuzzle().getId());
        int previousBest = Math.round(Objects.requireNonNullElse(bestScore, 0.0f));
        int added = Math.max(0, Math.round(score) - previousBest);
        current.setCorrect(correct);
        current.setScore(score);
        current.setFinished(true);
        if (added > 0) {
            user.setRating(rating + added);
        }
        return new RatingChange(added, rating + added);
    }

    public record RatingChange(int added, int total) {}


    @Override
    public JpaRepository<Decision, Long> getRepository() {
        return decisionRepository;
    }

    @Override
    public LazyInitializerService getLazyInitializerService() {
        return lazyInitializerService;
    }
}
