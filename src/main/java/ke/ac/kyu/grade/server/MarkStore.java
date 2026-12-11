package ke.ac.kyu.grade.server;

import ke.ac.kyu.grade.api.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe mark store. Replaces the HashMap + unsynchronised counter of the Section 4 code:
 * ConcurrentHashMap makes each put/get atomic and AtomicInteger removes the lost-update race on 'submitted'.
 * The key is a (student, unit) pair, so "AB"+"C1" and "ABC"+"1" can no longer collide as with sid + unit.
 */
public final class MarkStore implements MarkRepository {
    private record Key(String studentId, String unitCode) { }

    private final Map<Key, Integer> marks = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> studentsByUnit = new ConcurrentHashMap<>();
    private final Set<String> students = ConcurrentHashMap.newKeySet();
    private final AtomicInteger submitted = new AtomicInteger();
    private final int min, max;

    public MarkStore(int min, int max) { this.min = min; this.max = max; }

    public void validate(String studentId, String unitCode, int mark) throws InvalidMarkException {
        if (studentId == null || studentId.isBlank()) throw new InvalidMarkException("Student id is blank");
        if (unitCode == null || unitCode.isBlank()) throw new InvalidMarkException("Unit code is blank");
        if (mark < min || mark > max)
            throw new InvalidMarkException("Mark " + mark + " is outside " + min + ".." + max);
    }

    public void put(String studentId, String unitCode, int mark) throws InvalidMarkException {
        validate(studentId, unitCode, mark);
        marks.put(new Key(studentId, unitCode), mark);
        students.add(studentId);
        studentsByUnit.computeIfAbsent(unitCode, u -> ConcurrentHashMap.newKeySet()).add(studentId);
        submitted.incrementAndGet();
    }

    public int get(String studentId, String unitCode) throws UnknownStudentException, MarkNotFoundException {
        if (studentId == null || !students.contains(studentId)) throw new UnknownStudentException(studentId);
        Integer m = marks.get(new Key(studentId, unitCode));
        if (m == null) throw new MarkNotFoundException(studentId, unitCode);
        return m;
    }

    /** Snapshot copy: callers may iterate it without holding any lock. */
    public List<String> studentsWithMarks(String unitCode) {
        Set<String> s = studentsByUnit.get(unitCode);
        return s == null ? List.of() : new ArrayList<>(s);
    }

    public int submittedCount() { return submitted.get(); }

    @Override public void close() { }
}
