package com.educode.educodeApi.mappers;

import com.educode.educodeApi.DTO.homework.HomeworkCreateDTO;
import com.educode.educodeApi.DTO.homework.HomeworkUpdateDTO;
import com.educode.educodeApi.DTO.homework.HomeworkViewDTO;
import com.educode.educodeApi.models.Group;
import com.educode.educodeApi.models.Homework;
import com.educode.educodeApi.models.Puzzle;
import com.educode.educodeApi.utils.StdOptional;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class HomeworkMapper {

    public Homework fromDTO(HomeworkCreateDTO dto, Group group, Puzzle puzzle) {
        Homework homework = new Homework();
        homework.setTitle(dto.title());
        homework.setContent(dto.content());
        homework.setGroup(group);
        homework.setPuzzle(puzzle);
        homework.setDeadline(dto.deadline());
        return homework;
    }

    public void setFromUpdateDTO(Homework homework, HomeworkUpdateDTO dto, Puzzle puzzle) {
        homework.setTitle(dto.title());
        homework.setContent(dto.content());
        homework.setPuzzle(puzzle);
        homework.setDeadline(dto.deadline());
    }

    public HomeworkViewDTO toViewDTO(Homework homework, StdOptional<Group> groupOptional) {
        if (homework == null) return null;

        Group group = groupOptional.orElseGet(homework::getGroup);

        return new HomeworkViewDTO(
                homework.getId(),
                homework.getTitle(),
                homework.getContent(),
                group != null ? group.getId() : null,
                group != null ? group.getTitle() : null,
                homework.getPuzzle() != null ? homework.getPuzzle().getId() : null,
                homework.getPuzzle() != null ? homework.getPuzzle().getTitle() : null,
                homework.getCreatedAt(),
                homework.getUpdatedAt(),
                homework.getDeadline(),
                false,
                0,
                isExpired(homework.getDeadline())
        );
    }

    public HomeworkViewDTO toViewDTO(Homework homework) {
        return toViewDTO(homework, StdOptional.empty());
    }

    public HomeworkViewDTO enrichWithSubmissionInfo(HomeworkViewDTO dto, boolean hasSubmitted) {
        return new HomeworkViewDTO(
                dto.id(),
                dto.title(),
                dto.content(),
                dto.groupId(),
                dto.groupTitle(),
                dto.puzzleId(),
                dto.puzzleTitle(),
                dto.createdAt(),
                dto.updatedAt(),
                dto.deadline(),
                hasSubmitted,
                dto.submissionsCount(),
                dto.isExpired()
        );
    }

    public HomeworkViewDTO enrichWithSubmissionsCount(HomeworkViewDTO dto, long submissionsCount) {
        return new HomeworkViewDTO(
                dto.id(),
                dto.title(),
                dto.content(),
                dto.groupId(),
                dto.groupTitle(),
                dto.puzzleId(),
                dto.puzzleTitle(),
                dto.createdAt(),
                dto.updatedAt(),
                dto.deadline(),
                dto.hasSubmitted(),
                submissionsCount,
                dto.isExpired()
        );
    }

    private boolean isExpired(LocalDateTime deadline) {
        return deadline != null && deadline.isBefore(LocalDateTime.now());
    }
}
