package com.educode.educodeApi.DTO.group;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GroupUpdateDTO {
    @NotNull(message = "Назва групи не може бути порожньою")
    @Size(min = 5, max = 100, message = "Назва групи має бути від 5 до 100 символів")
    private final String title;
    @NotNull(message = "Опис групи не може бути порожнім")
    @Size(max = 1000, message = "Опис групи має бути до 1000 символів")
    private final String description;
    private Long parentId;
    private boolean parentSpecified;

    @JsonCreator
    public GroupUpdateDTO(@JsonProperty("title") String title, @JsonProperty("description") String description) {
        this.title = title;
        this.description = description;
    }

    @JsonSetter("parentId")
    public void setParentId(Long parentId) {
        this.parentId = parentId;
        this.parentSpecified = true;
    }

    public String title() { return title; }
    public String description() { return description; }
    public Long parentId() { return parentId; }
    public boolean parentSpecified() { return parentSpecified; }
}
