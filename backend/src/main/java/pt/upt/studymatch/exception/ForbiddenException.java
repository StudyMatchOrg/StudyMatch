package pt.upt.studymatch.exception;

// Returns 403 Forbidden: logged in, but not allowed to change this particular data (e.g. the
// grades of a course unit the teacher is not in charge of)
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
