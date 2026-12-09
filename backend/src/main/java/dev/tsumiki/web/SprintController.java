package dev.tsumiki.web;

import dev.tsumiki.common.Actor;
import dev.tsumiki.sprint.CompleteSprintCommand;
import dev.tsumiki.sprint.CreateSprintCommand;
import dev.tsumiki.sprint.SprintService;
import dev.tsumiki.sprint.SprintState;
import dev.tsumiki.sprint.SprintView;
import dev.tsumiki.sprint.UpdateSprintCommand;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
class SprintController {

    private final SprintService sprintService;

    @GetMapping("/projects/{key}/sprints")
    List<SprintView> listSprints(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @RequestParam(required = false) SprintState state) {
        return sprintService.list(actor, key, state);
    }

    @PostMapping("/projects/{key}/sprints")
    @ResponseStatus(HttpStatus.CREATED)
    SprintView createSprint(@AuthenticationPrincipal Actor actor, @PathVariable String key,
            @Valid @RequestBody CreateSprintCommand body) {
        return sprintService.create(actor, key, body);
    }

    @PatchMapping("/sprints/{id}")
    SprintView updateSprint(@AuthenticationPrincipal Actor actor, @PathVariable long id,
            @Valid @RequestBody UpdateSprintCommand body) {
        return sprintService.update(actor, id, body);
    }

    @PostMapping("/sprints/{id}/start")
    SprintView startSprint(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        return sprintService.start(actor, id);
    }

    @PostMapping("/sprints/{id}/complete")
    SprintView completeSprint(@AuthenticationPrincipal Actor actor, @PathVariable long id,
            @Valid @RequestBody CompleteSprintCommand body) {
        return sprintService.complete(actor, id, body);
    }

    @DeleteMapping("/sprints/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteSprint(@AuthenticationPrincipal Actor actor, @PathVariable long id) {
        sprintService.delete(actor, id);
    }
}
