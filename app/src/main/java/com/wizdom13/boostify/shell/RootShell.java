package com.wizdom13.boostify.shell;

import java.io.*;
import java.util.*;

public final class RootShell {
    private RootShell() {}

    public static class Result {
        public final int code;
        public final List<String> out;
        public final List<String> err;
        public Result(int c, List<String> o, List<String> e) { code = c; out = o; err = e; }
        public String stdout() { return String.join("\n", out); }
        public String stderr() { return String.join("\n", err); }
    }

    public static Result run(String cmd) {
        Process proc = null;
        try {
            proc = Runtime.getRuntime().exec(new String[]{"su","-c", cmd});
            try (BufferedReader o = new BufferedReader(new InputStreamReader(proc.getInputStream()));
                 BufferedReader e = new BufferedReader(new InputStreamReader(proc.getErrorStream()))) {

                List<String> out = new ArrayList<>(), err = new ArrayList<>();
                String line;
                while ((line = o.readLine()) != null) out.add(line);
                while ((line = e.readLine()) != null) err.add(line);
                int code = proc.waitFor();
                return new Result(code, out, err);
            }
        } catch (Exception ex) {
            return new Result(255, Collections.emptyList(), Collections.singletonList(ex.toString()));
        } finally {
            if (proc != null) proc.destroy();
        }
    }

    public static boolean ok() { return run("id").code == 0; }
}
