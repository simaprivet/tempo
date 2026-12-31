package io.simaprivet.planner;

import java.time.LocalDate;
import java.util.Set;

/** Recompute from distinct completion dates so undo and trash are reversible. */
final class Streak {
    enum State { WAITING, EARNED, AT_RISK, RECOVERED }
    final int count;
    final State state;

    private Streak(int count,State state){
        this.count=count;
        this.state=state;
    }

    static Streak at(Set<String> completed,LocalDate today){
        LocalDate yesterday=today.minusDays(1),before=today.minusDays(2);
        boolean done=completed.contains(today.toString());
        boolean prior=completed.contains(yesterday.toString());
        boolean recovery=!prior&&completed.contains(before.toString());
        if(!done&&!prior&&!recovery)return new Streak(0,State.WAITING);
        State state=done?(recovery?State.RECOVERED:State.EARNED)
                        :(recovery?State.AT_RISK:State.WAITING);
        LocalDate day=done?today:prior?yesterday:before;
        int count=1;
        while(true){
            day=day.minusDays(1);
            if(completed.contains(day.toString()))count++;
            else{
                // A single missed date bridges the streak but earns no point.
                day=day.minusDays(1);
                if(!completed.contains(day.toString()))break;
            }
        }
        return new Streak(count,state);
    }
}
