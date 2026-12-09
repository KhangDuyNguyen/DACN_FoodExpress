package vn.hutech.fooddelivery.assignment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.util.*;
import vn.hutech.fooddelivery.driver.performance.DriverPerformanceRepository.Performance;
import static org.junit.jupiter.api.Assertions.*;
class DriverAssignmentScoringTest {
 final DriverAssignmentScoring scoring=new DriverAssignmentScoring();
 Performance p(long delivered,long a,long rejected,Double rating){return new Performance(delivered,a,rejected,rating==null?0:1,rating,a+rejected==0?null:(double)a/(a+rejected));}
 @ParameterizedTest @CsvSource({"0,50","5,25","10,16.666666666666668","20,10"})
 void distanceExamples(double d,double expected){assertEquals(expected,scoring.score(d,p(0,0,0,null)).distance(),1e-12);}
 @Test void distanceRemainsStrictlyDecreasingBeyondFive(){double last=51;for(double d:new double[]{0,1,5,10,20,100,1000,20000}){double next=scoring.score(d,p(0,0,0,null)).distance();assertTrue(next<last);last=next;}}
 @Test void newDriverIgnoresAllObservedMetrics(){for(long n:new long[]{0,1,9}){assertEquals(65,scoring.score(5,p(n,0,100,1.0)).total());assertEquals(65,scoring.score(5,p(n,100,0,5.0)).total());}}
 @Test void experiencedExampleAndFixedCompletion(){var s=scoring.score(5,p(10,8,2,4.5));assertEquals(20,s.completion());assertEquals(70,s.total());}
 @Test void missingAcceptanceOnly(){var s=scoring.score(5,p(100,0,0,5.0));assertEquals(16,s.acceptance());assertEquals(10,s.rating());}
 @Test void missingRatingOnly(){var s=scoring.score(5,p(100,1,0,null));assertEquals(20,s.acceptance());assertEquals(8,s.rating());}
 @Test void missingBoth(){assertEquals(69,scoring.score(5,p(10,0,0,null)).total());}
 @Test void realZeroAcceptance(){assertEquals(0,scoring.score(5,p(10,0,5,4.0)).acceptance());}
 @Test void boundaryNineToTenAndLifetimeNotRecency(){assertEquals(65,scoring.score(5,p(9,1,0,5.0)).total());assertEquals(75,scoring.score(5,p(10,1,0,5.0)).total());assertEquals(75,scoring.score(5,p(10000,1,0,5.0)).total());}
 @Test void maxima(){assertEquals(90,scoring.score(0,p(9,1,0,5.0)).total());assertEquals(100,scoring.score(0,p(10,1,0,5.0)).total());}
 @Test void newAndExperiencedShareRanking(){assertEquals(List.of(2L,1L),scoring.rank(List.of(new RankedDriver(1,5),new RankedDriver(2,5)),Map.of(1L,p(9,1,0,5.0),2L,p(10,1,0,5.0))).stream().map(RankedDriver::driverId).toList());}
 @Test void fartherBetterPerformerWins(){assertEquals(List.of(2L,1L),scoring.rank(List.of(new RankedDriver(1,1),new RankedDriver(2,5)),Map.of(1L,p(10,0,1,1.0),2L,p(10,1,0,5.0))).stream().map(RankedDriver::driverId).toList());}
 @Test void exactTotalTieThenDistanceThenId(){var a=new DriverAssignmentScoring.ScoredDriver(new RankedDriver(9,1.25),new DriverAssignmentScoring.Score(40,20,5,5));var b=new DriverAssignmentScoring.ScoredDriver(new RankedDriver(2,5),new DriverAssignmentScoring.Score(25,20,20,5));assertTrue(DriverAssignmentScoring.ORDER.compare(a,b)<0);var c=new DriverAssignmentScoring.ScoredDriver(new RankedDriver(3,1.25),a.score());assertTrue(DriverAssignmentScoring.ORDER.compare(c,a)<0);}
 @Test void tinyScoreDifferenceIsNotRoundedIntoTie(){var a=new DriverAssignmentScoring.ScoredDriver(new RankedDriver(1,1),new DriverAssignmentScoring.Score(25,20,20,5));var b=new DriverAssignmentScoring.ScoredDriver(new RankedDriver(2,5),new DriverAssignmentScoring.Score(25.00000001,20,20,5));assertTrue(DriverAssignmentScoring.ORDER.compare(b,a)<0);}
}
