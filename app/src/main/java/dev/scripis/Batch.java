package dev.scripis;

import java.util.List;

final class Batch {
    interface Operation {
        String run(String id) throws Exception;
    }

    record Result(int completed, String error) {}

    static Result execute(List<String> ids, Operation operation) {
        int completed = 0;
        for (String id : ids) {
            try {
                String error = operation.run(id);
                if (error != null) return new Result(completed, error);
                completed++;
            } catch (Exception error) {
                String detail = error.getMessage();
                return new Result(completed, detail == null ? error.getClass().getSimpleName() : detail);
            }
        }
        return new Result(completed, null);
    }
}
