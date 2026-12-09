package dev.tsumiki.web;

import dev.tsumiki.common.Actor;
import dev.tsumiki.project.CreateProjectCommand;
import dev.tsumiki.project.ProjectService;
import dev.tsumiki.project.ProjectView;
import dev.tsumiki.project.UpdateProjectCommand;
import dev.tsumiki.user.UserView;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
class ProjectController {

    private final ProjectService projectService;

    @GetMapping
    List<ProjectView> listProjects(@AuthenticationPrincipal Actor actor) {
        return projectService.list(actor);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ProjectView createProject(@AuthenticationPrincipal Actor actor, @Valid @RequestBody CreateProjectCommand body) {
        return projectService.create(actor, body);
    }

    @GetMapping("/{key}")
    ProjectView getProject(@AuthenticationPrincipal Actor actor, @PathVariable String key) {
        return projectService.get(actor, key);
    }

    @PatchMapping("/{key}")
    ProjectView updateProject(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @Valid @RequestBody UpdateProjectCommand body) {
        return projectService.update(actor, key, body);
    }

    @DeleteMapping("/{key}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteProject(@AuthenticationPrincipal Actor actor, @PathVariable String key) {
        projectService.delete(actor, key);
    }

    @GetMapping("/{key}/members")
    List<UserView> listMembers(@AuthenticationPrincipal Actor actor, @PathVariable String key) {
        return projectService.members(actor, key);
    }

    @PutMapping("/{key}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void addMember(@AuthenticationPrincipal Actor actor, @PathVariable String key, @PathVariable long userId) {
        projectService.addMember(actor, key, userId);
    }

    @DeleteMapping("/{key}/members/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@AuthenticationPrincipal Actor actor, @PathVariable String key, @PathVariable long userId) {
        projectService.removeMember(actor, key, userId);
    }
}
