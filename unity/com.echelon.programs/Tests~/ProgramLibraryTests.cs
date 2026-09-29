using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Linq;
using Echelon.Programs;

namespace Echelon.Programs.Tests
{
    internal static class ProgramLibraryTests
    {
        private const double MetersPerSecondPerMph = 0.44704d;

        public static int Main()
        {
            var tests = new Action[]
            {
                BuiltInCatalogContainsTheTwelvePrograms,
                CsvFixtureMatchesEveryExpandedTarget,
                StableIdsSupportListingAndLookup,
                TargetLookupUsesHalfOpenFiniteIntervals,
                ExpandedTargetsAreReadOnly,
                CustomProgramsValidateAndExpand,
                InvalidProgramInputsAreRejected,
                SpeedConversionUsesExactMphFactor
            };

            var failures = new List<string>();
            foreach (var test in tests)
            {
                try
                {
                    test();
                    Console.WriteLine("PASS " + test.Method.Name);
                }
                catch (Exception exception)
                {
                    failures.Add(test.Method.Name + ": " + exception.Message);
                    Console.WriteLine("FAIL " + test.Method.Name + ": " + exception);
                }
            }

            Console.WriteLine("Ran " + tests.Length + " tests; " + failures.Count + " failed.");
            return failures.Count == 0 ? 0 : 1;
        }

        private static void BuiltInCatalogContainsTheTwelvePrograms()
        {
            var programs = ProgramCatalog.List();

            AssertEqual(12, programs.Count, "built-in program count");
            AssertEqual(490, programs.Sum(program => program.TotalMinutes), "total built-in minutes");
            AssertEqual("recovery_walk", programs[0].Id, "catalog order");
            AssertEqual("endurance_90", programs[programs.Count - 1].Id, "catalog order end");
            AssertEqual(15, ProgramCatalog.Get(ProgramIds.RecoveryWalk).TotalMinutes, "recovery duration");
            AssertEqual(90, ProgramCatalog.Get(ProgramIds.Endurance90).TotalMinutes, "endurance duration");
        }

        private static void CsvFixtureMatchesEveryExpandedTarget()
        {
            var expectedRows = ReadFixtureRows().ToList();
            var actualRows = new List<ExpectedRow>();

            foreach (var program in ProgramCatalog.List())
            {
                foreach (var target in program.ExpandPerMinute())
                {
                    actualRows.Add(new ExpectedRow(
                        program.Name,
                        program.TotalMinutes,
                        target.MinuteIndex,
                        target.MinuteIndex + 1,
                        PhaseText(target.Phase),
                        target.SpeedMph,
                        target.InclinePercent));
                }
            }

            AssertEqual(490, expectedRows.Count, "CSV row count");
            AssertEqual(expectedRows.Count, actualRows.Count, "expanded row count");
            for (var index = 0; index < expectedRows.Count; index++)
            {
                var expected = expectedRows[index];
                var actual = actualRows[index];
                AssertEqual(expected.Program, actual.Program, "program at row " + index);
                AssertEqual(expected.TotalMinutes, actual.TotalMinutes, "duration at row " + index);
                AssertEqual(expected.StartMinute, actual.StartMinute, "start at row " + index);
                AssertEqual(expected.EndMinute, actual.EndMinute, "end at row " + index);
                AssertEqual(expected.Phase, actual.Phase, "phase at row " + index);
                AssertNearlyEqual(expected.SpeedMph, actual.SpeedMph, "speed at row " + index);
                AssertNearlyEqual(expected.InclinePercent, actual.InclinePercent, "incline at row " + index);
            }
        }

        private static void StableIdsSupportListingAndLookup()
        {
            foreach (var program in ProgramCatalog.List())
            {
                AssertTrue(ProgramCatalog.TryGet(program.Id, out var found), "TryGet should find " + program.Id);
                AssertTrue(ReferenceEquals(program, found), "catalog should return the immutable built-in instance");
                AssertEqual(program.Id, found.Id, "lookup id");
            }

            AssertFalse(ProgramCatalog.TryGet("does_not_exist", out _), "TryGet unknown id");
            AssertThrows<KeyNotFoundException>(() => ProgramCatalog.Get("does_not_exist"), "Get unknown id");
            AssertThrows<ArgumentNullException>(() => ProgramCatalog.Get(null), "Get null id");
        }

        private static void TargetLookupUsesHalfOpenFiniteIntervals()
        {
            var program = ProgramCatalog.Get(ProgramIds.PowerWalk);
            AssertTrue(program.TryGetTargetAtSeconds(0d, out var first), "target at zero");
            AssertEqual(0, first.MinuteIndex, "zero minute");
            AssertTrue(program.TryGetTargetAtSeconds(59.999d, out var stillFirst), "target before first boundary");
            AssertEqual(0, stillFirst.MinuteIndex, "first half-open interval");
            AssertTrue(program.TryGetTargetAtSeconds(60d, out var second), "target at second boundary");
            AssertEqual(1, second.MinuteIndex, "second half-open interval");
            AssertTrue(program.TryGetTargetAtSeconds(program.TotalSeconds - 0.001d, out var final), "target before completion");
            AssertEqual(program.TotalMinutes - 1, final.MinuteIndex, "final interval");
            AssertFalse(program.TryGetTargetAtSeconds(program.TotalSeconds, out _), "completed program has no target");
            AssertFalse(program.TryGetTargetAtSeconds(-0.001d, out _), "negative elapsed seconds");
            AssertFalse(program.TryGetTargetAtSeconds(double.NaN, out _), "NaN elapsed seconds");
            AssertFalse(program.TryGetTargetAtSeconds(double.PositiveInfinity, out _), "infinite elapsed seconds");
        }

        private static void ExpandedTargetsAreReadOnly()
        {
            var program = ProgramCatalog.Get(ProgramIds.RecoveryWalk);
            var expanded = program.ExpandPerMinute();
            AssertTrue(ReferenceEquals(expanded, program.ExpandPerMinute()), "expansion should be stable and cached");
            AssertThrows<NotSupportedException>(() => ((IList<ProgramTarget>)expanded).Add(expanded[0]), "expanded targets are immutable");
            AssertThrows<NotSupportedException>(() => ((IList<ProgramSegment>)program.Segments).Clear(), "segments are immutable");
        }

        private static void CustomProgramsValidateAndExpand()
        {
            var custom = ProgramDefinition.Create(
                "custom_walk",
                "Custom Walk",
                new[]
                {
                    new ProgramSegment(60, 2.5d, 0d, ProgramPhase.WarmUp),
                    new ProgramSegment(120, 3.0d, 2d, ProgramPhase.Training)
                });

            AssertEqual(180, custom.TotalSeconds, "custom duration");
            AssertEqual(3, custom.TotalMinutes, "custom minutes");
            AssertEqual(3, custom.ExpandPerMinute().Count, "custom expansion count");
            AssertNearlyEqual(3.0d, custom.ExpandPerMinute()[2].SpeedMph, "custom repeated target");
            AssertTrue(custom.TryGetTargetAtSeconds(60d, out var target), "custom boundary target");
            AssertEqual(ProgramPhase.Training, target.Phase, "custom phase");
        }

        private static void InvalidProgramInputsAreRejected()
        {
            AssertThrows<ArgumentOutOfRangeException>(() => new ProgramSegment(0, 2d, 0d, ProgramPhase.Training), "zero segment duration");
            AssertThrows<ArgumentOutOfRangeException>(() => new ProgramSegment(60, -1d, 0d, ProgramPhase.Training), "negative speed");
            AssertThrows<ArgumentOutOfRangeException>(() => new ProgramSegment(60, 2d, -1d, ProgramPhase.Training), "negative incline");
            AssertThrows<ArgumentOutOfRangeException>(() => new ProgramSegment(60, double.NaN, 0d, ProgramPhase.Training), "NaN speed");
            AssertThrows<ArgumentNullException>(() => ProgramDefinition.Create("custom", "Custom", null), "null segments");
            AssertThrows<ArgumentException>(() => ProgramDefinition.Create("", "Custom", new[] { new ProgramSegment(60, 2d, 0d, ProgramPhase.Training) }), "empty id");
            AssertThrows<ArgumentException>(() => ProgramDefinition.Create("custom", "", new[] { new ProgramSegment(60, 2d, 0d, ProgramPhase.Training) }), "empty name");
            AssertThrows<ArgumentException>(() => ProgramDefinition.Create("custom", "Custom", new ProgramSegment[0]), "empty segments");
            AssertThrows<ArgumentException>(() => ProgramDefinition.Create("custom", "Custom", new[] { new ProgramSegment(30, 2d, 0d, ProgramPhase.Training) }), "non-minute segment total");
            AssertThrows<ArgumentException>(() => ProgramDefinition.Create("custom", "Custom", new[]
            {
                new ProgramSegment(30, 2d, 0d, ProgramPhase.Training),
                new ProgramSegment(30, 3d, 1d, ProgramPhase.Training)
            }), "non-minute individual segment");
        }

        private static void SpeedConversionUsesExactMphFactor()
        {
            var target = ProgramCatalog.Get(ProgramIds.SpeedLab).ExpandPerMinute()[10];
            AssertNearlyEqual(target.SpeedMph * MetersPerSecondPerMph, target.SpeedMetersPerSecond, "target speed conversion");
            var segment = new ProgramSegment(60, 5d, 1d, ProgramPhase.Training);
            AssertNearlyEqual(5d * MetersPerSecondPerMph, segment.SpeedMetersPerSecond, "segment speed conversion");
        }

        private static IEnumerable<ExpectedRow> ReadFixtureRows()
        {
            var path = Path.Combine(AppContext.BaseDirectory, "Fixtures", "minute_by_minute_speed_and_incline.csv");
            using (var reader = new StreamReader(path))
            {
                reader.ReadLine();
                string line;
                while ((line = reader.ReadLine()) != null)
                {
                    var fields = line.Split(',');
                    yield return new ExpectedRow(
                        fields[0],
                        int.Parse(fields[1], CultureInfo.InvariantCulture),
                        int.Parse(fields[2], CultureInfo.InvariantCulture),
                        int.Parse(fields[3], CultureInfo.InvariantCulture),
                        fields[4],
                        double.Parse(fields[5], CultureInfo.InvariantCulture),
                        double.Parse(fields[6], CultureInfo.InvariantCulture));
                }
            }
        }

        private static string PhaseText(ProgramPhase phase)
        {
            switch (phase)
            {
                case ProgramPhase.WarmUp:
                    return "Warm-up";
                case ProgramPhase.Training:
                    return "Training";
                case ProgramPhase.Recovery:
                    return "Recovery";
                case ProgramPhase.CoolDown:
                    return "Cool-down";
                default:
                    throw new ArgumentOutOfRangeException(nameof(phase));
            }
        }

        private static void AssertTrue(bool value, string message)
        {
            if (!value)
            {
                throw new InvalidOperationException(message);
            }
        }

        private static void AssertFalse(bool value, string message)
        {
            AssertTrue(!value, message);
        }

        private static void AssertEqual<T>(T expected, T actual, string message)
        {
            if (!EqualityComparer<T>.Default.Equals(expected, actual))
            {
                throw new InvalidOperationException(message + ": expected " + expected + ", got " + actual);
            }
        }

        private static void AssertNearlyEqual(double expected, double actual, string message)
        {
            if (Math.Abs(expected - actual) > 0.0000001d)
            {
                throw new InvalidOperationException(message + ": expected " + expected.ToString(CultureInfo.InvariantCulture) + ", got " + actual.ToString(CultureInfo.InvariantCulture));
            }
        }

        private static void AssertThrows<TException>(Action action, string message)
            where TException : Exception
        {
            try
            {
                action();
            }
            catch (TException)
            {
                return;
            }
            catch (Exception exception)
            {
                throw new InvalidOperationException(message + ": expected " + typeof(TException).Name + ", got " + exception.GetType().Name);
            }

            throw new InvalidOperationException(message + ": expected " + typeof(TException).Name);
        }

        private sealed class ExpectedRow
        {
            public ExpectedRow(string program, int totalMinutes, int startMinute, int endMinute, string phase, double speedMph, double inclinePercent)
            {
                Program = program;
                TotalMinutes = totalMinutes;
                StartMinute = startMinute;
                EndMinute = endMinute;
                Phase = phase;
                SpeedMph = speedMph;
                InclinePercent = inclinePercent;
            }

            public string Program { get; private set; }
            public int TotalMinutes { get; private set; }
            public int StartMinute { get; private set; }
            public int EndMinute { get; private set; }
            public string Phase { get; private set; }
            public double SpeedMph { get; private set; }
            public double InclinePercent { get; private set; }
        }
    }
}
