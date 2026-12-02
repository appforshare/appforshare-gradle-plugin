package io.appforshare.gradle;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * Where the build came from (commit, branch, git tag, CI run, repository, CI build number), read from the variables each
 * CI sets; the same rules as the npm CLI (packages/cli/src/ci-facts.ts). The server cleans every value again (https only,
 * no query or credentials kept), and Pro and Team keep them.
 */
final class CiFacts {
    private CiFacts() {}

    static Map<String, Object> read(Function<String, String> env) {
        Map<String, Object> f = new LinkedHashMap<>();
        if ("true".equals(env.apply("GITHUB_ACTIONS"))) {
            String server = or(v(env, "GITHUB_SERVER_URL"), "https://github.com");
            String repo = v(env, "GITHUB_REPOSITORY");
            boolean tag = "tag".equals(env.apply("GITHUB_REF_TYPE"));
            put(f, "ciProvider", "github");
            put(f, "commit", v(env, "GITHUB_SHA"));
            put(f, "branch", tag ? null : or(v(env, "GITHUB_HEAD_REF"), v(env, "GITHUB_REF_NAME")));
            put(f, "tag", tag ? v(env, "GITHUB_REF_NAME") : null);
            put(f, "repoUrl", repo == null ? null : server + "/" + repo);
            String run = v(env, "GITHUB_RUN_ID");
            put(f, "ciRunUrl", repo == null || run == null ? null : server + "/" + repo + "/actions/runs/" + run);
            put(f, "buildNumber", v(env, "GITHUB_RUN_NUMBER"));
        } else if ("true".equals(env.apply("GITLAB_CI"))) {
            put(f, "ciProvider", "gitlab");
            put(f, "commit", v(env, "CI_COMMIT_SHA"));
            put(f, "branch", or(v(env, "CI_COMMIT_BRANCH"), v(env, "CI_MERGE_REQUEST_SOURCE_BRANCH_NAME")));
            put(f, "tag", v(env, "CI_COMMIT_TAG"));
            put(f, "repoUrl", v(env, "CI_PROJECT_URL"));
            put(f, "ciRunUrl", or(v(env, "CI_PIPELINE_URL"), v(env, "CI_JOB_URL")));
            put(f, "buildNumber", or(v(env, "CI_PIPELINE_IID"), v(env, "CI_PIPELINE_ID")));
        } else if ("true".equals(env.apply("BITRISE_IO")) || v(env, "BITRISE_BUILD_URL") != null) {
            put(f, "ciProvider", "bitrise");
            put(f, "commit", or(v(env, "GIT_CLONE_COMMIT_HASH"), v(env, "BITRISE_GIT_COMMIT")));
            put(f, "branch", v(env, "BITRISE_GIT_BRANCH"));
            put(f, "tag", v(env, "BITRISE_GIT_TAG"));
            put(f, "repoUrl", v(env, "GIT_REPOSITORY_URL"));
            put(f, "ciRunUrl", v(env, "BITRISE_BUILD_URL"));
            put(f, "buildNumber", v(env, "BITRISE_BUILD_NUMBER"));
        } else if (v(env, "CM_BUILD_ID") != null) {
            String app = v(env, "CM_PROJECT_ID");
            put(f, "ciProvider", "codemagic");
            put(f, "commit", v(env, "CM_COMMIT"));
            put(f, "branch", v(env, "CM_BRANCH"));
            put(f, "tag", v(env, "CM_TAG"));
            put(f, "ciRunUrl", app == null ? null : "https://codemagic.io/app/" + app + "/build/" + v(env, "CM_BUILD_ID"));
            put(f, "buildNumber", v(env, "BUILD_NUMBER"));
        } else if ("true".equals(env.apply("CIRCLECI"))) {
            put(f, "ciProvider", "circleci");
            put(f, "commit", v(env, "CIRCLE_SHA1"));
            put(f, "branch", v(env, "CIRCLE_BRANCH"));
            put(f, "tag", v(env, "CIRCLE_TAG"));
            put(f, "repoUrl", v(env, "CIRCLE_REPOSITORY_URL"));
            put(f, "ciRunUrl", v(env, "CIRCLE_BUILD_URL"));
            put(f, "buildNumber", v(env, "CIRCLE_BUILD_NUM"));
        } else if ("true".equalsIgnoreCase(or(env.apply("TF_BUILD"), ""))) {
            String[] pr = ref(v(env, "SYSTEM_PULLREQUEST_SOURCEBRANCH"));
            String[] r = ref(v(env, "BUILD_SOURCEBRANCH"));
            String coll = v(env, "SYSTEM_COLLECTIONURI");
            String proj = v(env, "SYSTEM_TEAMPROJECT");
            String id = v(env, "BUILD_BUILDID");
            put(f, "ciProvider", "azure");
            put(f, "commit", v(env, "BUILD_SOURCEVERSION"));
            put(f, "branch", or(pr[0], r[0]));
            put(f, "tag", r[1]);
            put(f, "repoUrl", v(env, "BUILD_REPOSITORY_URI"));
            put(f, "ciRunUrl", coll == null || proj == null || id == null ? null
                : coll.replaceAll("/?$", "/") + URLEncoder.encode(proj, StandardCharsets.UTF_8).replace("+", "%20") + "/_build/results?buildId=" + id);
            put(f, "buildNumber", v(env, "BUILD_BUILDNUMBER"));
        } else if (v(env, "BITBUCKET_BUILD_NUMBER") != null) {
            String full = v(env, "BITBUCKET_REPO_FULL_NAME");
            put(f, "ciProvider", "bitbucket");
            put(f, "commit", v(env, "BITBUCKET_COMMIT"));
            put(f, "branch", v(env, "BITBUCKET_BRANCH"));
            put(f, "tag", v(env, "BITBUCKET_TAG"));
            put(f, "repoUrl", full == null ? null : "https://bitbucket.org/" + full);
            put(f, "ciRunUrl", full == null ? null : "https://bitbucket.org/" + full + "/pipelines/results/" + v(env, "BITBUCKET_BUILD_NUMBER"));
            put(f, "buildNumber", v(env, "BITBUCKET_BUILD_NUMBER"));
        } else if (v(env, "JENKINS_URL") != null || v(env, "JENKINS_HOME") != null) {
            String tag = v(env, "TAG_NAME");
            String gb = v(env, "GIT_BRANCH");
            put(f, "ciProvider", "jenkins");
            put(f, "commit", v(env, "GIT_COMMIT"));
            put(f, "branch", tag != null ? null : or(v(env, "BRANCH_NAME"), gb == null ? null : gb.replaceFirst("^(?:origin|refs/remotes/origin)/", "")));
            put(f, "tag", tag);
            put(f, "repoUrl", v(env, "GIT_URL"));
            put(f, "ciRunUrl", v(env, "BUILD_URL"));
            put(f, "buildNumber", v(env, "BUILD_NUMBER"));
        }
        return f;
    }

    private static String v(Function<String, String> env, String name) {
        String x = env.apply(name);
        return x == null || x.isBlank() ? null : x.trim();
    }

    private static String or(String a, String b) {
        return a != null ? a : b;
    }

    /** refs/heads/x = {branch, null}; refs/tags/x = {null, tag}; other refs/ = nothing; a plain name = branch. */
    private static String[] ref(String r) {
        if (r == null) return new String[] {null, null};
        if (r.startsWith("refs/heads/")) return new String[] {r.substring(11), null};
        if (r.startsWith("refs/tags/")) return new String[] {null, r.substring(10)};
        if (r.startsWith("refs/")) return new String[] {null, null};
        return new String[] {r, null};
    }

    private static void put(Map<String, Object> f, String k, String val) {
        if (val != null && !val.isBlank()) f.put(k, val);
    }
}
