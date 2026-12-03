package com.careerpilot.cli;

import com.careerpilot.agent.AgentController;
import com.careerpilot.agent.AgentRun;
import com.careerpilot.candidates.CandidateService;
import com.careerpilot.candidates.FactType;
import com.careerpilot.candidates.ProfileFact;
import com.careerpilot.common.DomainException;
import com.careerpilot.common.Json;
import com.careerpilot.jobs.JobImportService;
import com.careerpilot.users.AuthService;
import com.careerpilot.users.User;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * KUMA evaluation entry point: {@code java -jar my-agent.jar --eval-session}.
 * One JSON line per input on stdin, one JSON line per answer on stdout. One session per Case: the demo student, profile,
 * jobs and the agent's current run live across all inputs. Diagnostics go to stderr only.
 */
public final class EvalSession {
    static final Pattern YES = Pattern.compile("^\\s*(yes|y|approve|approved|ok|okay|go ahead|do it|sure)\\b.*", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    static final Pattern NO = Pattern.compile("^\\s*(no|n|reject|rejected|don't|do not|skip)\\b.*", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final AgentController agent;
    private final User user;
    static final Pattern REFERS_BACK = Pattern.compile("\\b(that|this|the same|same|the)\\s+(posting|job|role|position|co-?op)\\b", Pattern.CASE_INSENSITIVE);

    private AgentRun current;
    private java.util.UUID lastFocusJob;

    EvalSession(AgentController agent, User user) {
        this.agent = agent;
        this.user = user;
    }

    /** Boots the core, creates the demo student with a verified profile and a few saved jobs. */
    static EvalSession start(Path assets) {
        AuthService auth = CliRuntime.bean(AuthService.class);
        User u = auth.register("eval-student-" + System.nanoTime() + "@example.com", "eval-password-1", "Jane Student");
        CandidateService profile = CliRuntime.bean(CandidateService.class);
        profile.updateProfile(u, Map.of("full_name", "Jane Student", "headline", "CS student seeking a backend co-op",
                "location", "Toronto, ON", "email", "jane.student@example.com"));
        List<ProfileFact> facts = new ArrayList<>();
        facts.add(profile.addFact(u, FactType.EDUCATION, Map.of("institution", "York University", "program", "Computer Science",
                "credential", "BSc", "start_date", "2023-09", "end_date", "2027-04")));
        facts.add(profile.addFact(u, FactType.EXPERIENCE, Map.of("title", "Software Developer Intern", "organization", "Acme Corp",
                "start_date", "2025-05", "end_date", "2025-08",
                "bullets", List.of("Built a REST API with Python and Django", "Wrote SQL queries and PostgreSQL migrations", "Containerized the service with Docker"))));
        for (String skill : List.of("Python", "Django", "Java", "Spring Boot", "SQL", "PostgreSQL", "Docker", "Git"))
            facts.add(profile.addFact(u, FactType.SKILL, Map.of("name", skill)));
        profile.verifyFacts(u, facts.stream().map(ProfileFact::getId).toList(), Map.of());
        profile.updateCareerGoal(u, Map.of("goal_type", "COOP", "work_term", "Summer 2027", "target_roles", "backend, data"));
        Path csv = assets.resolve("jobs.csv");
        if (Files.isRegularFile(csv)) {
            try {
                CliRuntime.bean(JobImportService.class).createBatch(u, "file", Map.of("csv", Files.readString(csv)));
            } catch (IOException e) {
                System.err.println("could not read " + csv + ": " + e.getMessage());
            }
        }
        return new EvalSession(CliRuntime.bean(AgentController.class), u);
    }

    /** Handles one student message and returns the agent's visible answer. */
    String respond(String input) {
        if (input == null || input.isBlank()) return "Please tell me what you want CareerPilot to do.";
        try {
            if (current != null && AgentRun.AWAITING_APPROVAL.equals(current.getStatus())) {
                if (YES.matcher(input).matches()) return describe(current = agent.resumeRun(user, current.getId(), true, ""));
                if (NO.matcher(input).matches()) return describe(current = agent.resumeRun(user, current.getId(), false, input.strip()));
            } else if (current != null && AgentRun.AWAITING_INPUT.equals(current.getStatus())) {
                String choice = matchOption(current, input);
                if (choice != null) return describe(current = agent.answer(user, current.getId(), choice));
            }
            // "that posting" means the job the previous run settled on
            java.util.UUID focus = REFERS_BACK.matcher(input.replaceAll("(?is)\\s*quoted material:.*$", "")).find() ? lastFocusJob : null;
            current = agent.runGoal(user, input, null, focus, null);
            Object found = current.getContext().get("focus_job_id");
            if (found != null) lastFocusJob = java.util.UUID.fromString(found.toString());
            return describe(current);
        } catch (DomainException e) {
            return "CareerPilot could not do that: " + e.getMessage();
        }
    }

    /** Maps free text to an offered option id, "continue" or "stop"; null when the text is a new goal. */
    @SuppressWarnings("unchecked")
    static String matchOption(AgentRun run, String input) {
        String text = input.strip().toLowerCase();
        if (Set.of("stop", "cancel", "no").contains(text)) return "stop";
        if (Set.of("continue", "yes", "go on", "continue anyway").contains(text) || YES.matcher(input).matches()) return "continue";
        for (Map<String, Object> option : (List<Map<String, Object>>) run.getPending().getOrDefault("options", List.of())) {
            String id = String.valueOf(option.get("id")).toLowerCase(), label = String.valueOf(option.get("label")).toLowerCase();
            if (text.equals(id) || text.equals(label) || (!label.isEmpty() && text.contains(label))) return String.valueOf(option.get("id"));
        }
        return null;
    }

    String describe(AgentRun run) {
        StringBuilder sb = new StringBuilder();
        Object refusal = run.getContext().get("refusal");
        if (refusal != null && !run.getSummary().contains(String.valueOf(refusal))) sb.append(refusal).append('\n');  // say it up front, not only at the end
        List<Map<String, Object>> plan = run.getPlan();
        for (int i = 0; i < plan.size(); i++) {
            Map<String, Object> s = plan.get(i);
            Object status = s.get("status");
            if (status != null) sb.append(i + 1).append(". ").append(s.get("tool")).append(" - ").append(status).append(": ").append(s.get("observation")).append('\n');
        }
        switch (run.getStatus()) {
            case AgentRun.AWAITING_APPROVAL -> sb.append("I need your approval before I continue: ").append(run.getPending().get("description"))
                    .append(". Reply yes to approve or no to reject.");
            case AgentRun.AWAITING_INPUT -> {
                sb.append("Question: ").append(run.getPending().get("question")).append('\n');
                for (Object o : (List<?>) run.getPending().get("options"))
                    sb.append("- ").append(((Map<?, ?>) o).get("id")).append(": ").append(((Map<?, ?>) o).get("label")).append('\n');
            }
            default -> {
                if (!run.getSummary().isEmpty()) sb.append(run.getSummary());
                if (!run.getError().isEmpty()) sb.append("\nStopped: ").append(run.getError());
            }
        }
        return sb.toString().strip();
    }

    /** The JSON-line loop. Returns the process exit code. */
    static int loop(InputStream in, PrintStream out, EvalSession session) throws IOException {
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) continue;
            Map<String, Object> request = Json.map(line);
            Map<String, Object> reply = new LinkedHashMap<>();
            reply.put("id", String.valueOf(request.get("id")));
            reply.put("output", session.respond(String.valueOf(request.getOrDefault("input", ""))));
            reply.put("telemetry_export_ok", false);  // no OTel capture yet; never claim an export that was not checked
            out.println(Json.MAPPER.writeValueAsString(reply));
            out.flush();
            if (out.checkError()) throw new IllegalStateException("response pipe closed");
        }
        return 0;
    }

    static int run() {
        PrintStream realOut = System.out;
        System.setOut(System.err);  // stdout is for JSON lines only
        try {
            String assets = System.getenv().getOrDefault("CAREERPILOT_EVAL_ASSETS", "/workspace/assets");
            return loop(System.in, realOut, start(Path.of(assets)));
        } catch (Exception e) {
            System.err.println("Evaluation failed: " + e);
            return 1;
        } finally {
            CliRuntime.shutdown();
        }
    }
}
