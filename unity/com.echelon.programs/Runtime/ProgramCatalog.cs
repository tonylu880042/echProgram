using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;

namespace Echelon.Programs
{
    /// <summary>Read-only access to the built-in fixed treadmill programs.</summary>
    public static class ProgramCatalog
    {
        private static readonly ReadOnlyCollection<ProgramDefinition> programs = CreatePrograms();
        private static readonly Dictionary<string, ProgramDefinition> byId = CreateLookup(programs);

        public static IReadOnlyList<ProgramDefinition> List()
        {
            return programs;
        }

        public static ProgramDefinition Get(string id)
        {
            if (id == null)
            {
                throw new ArgumentNullException(nameof(id));
            }

            ProgramDefinition program;
            if (!byId.TryGetValue(id, out program))
            {
                throw new KeyNotFoundException("Unknown program id: " + id);
            }

            return program;
        }

        public static bool TryGet(string id, out ProgramDefinition program)
        {
            if (id == null)
            {
                program = null;
                return false;
            }

            return byId.TryGetValue(id, out program);
        }

        private static ReadOnlyCollection<ProgramDefinition> CreatePrograms()
        {
            return new ReadOnlyCollection<ProgramDefinition>(new List<ProgramDefinition>
            {
                ProgramDefinition.Create(ProgramIds.RecoveryWalk, "RECOVERY WALK", new[]
                {
                    S(2, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.0d, 0d, ProgramPhase.WarmUp),
                    S(1, 2.1d, 0d, ProgramPhase.WarmUp), S(1, 2.2d, 0d, ProgramPhase.WarmUp),
                    S(5, 2.2d, 0d, ProgramPhase.Training), S(1, 2.2d, 0d, ProgramPhase.CoolDown),
                    S(1, 2.1d, 0d, ProgramPhase.CoolDown), S(1, 2.0d, 0d, ProgramPhase.CoolDown),
                    S(2, 1.9d, 0d, ProgramPhase.CoolDown)
                }),
                ProgramDefinition.Create(ProgramIds.PowerWalk, "POWER WALK", new[]
                {
                    S(1, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.1d, 0d, ProgramPhase.WarmUp),
                    S(1, 2.3d, 0d, ProgramPhase.WarmUp), S(1, 2.5d, 0d, ProgramPhase.WarmUp),
                    S(1, 2.7d, 0d, ProgramPhase.WarmUp), S(5, 2.7d, 1d, ProgramPhase.Training),
                    S(5, 3.0d, 2d, ProgramPhase.Training), S(1, 3.0d, 1d, ProgramPhase.CoolDown),
                    S(1, 2.7d, 0d, ProgramPhase.CoolDown), S(1, 2.4d, 0d, ProgramPhase.CoolDown),
                    S(1, 2.1d, 0d, ProgramPhase.CoolDown), S(1, 1.9d, 0d, ProgramPhase.CoolDown)
                }),
                ProgramDefinition.Create(ProgramIds.WalkAndRun, "WALK + RUN", new[]
                {
                    S(1, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.1d, 0d, ProgramPhase.WarmUp),
                    S(1, 2.3d, 0d, ProgramPhase.WarmUp), S(1, 2.6d, 0d, ProgramPhase.WarmUp),
                    S(1, 2.8d, 0d, ProgramPhase.WarmUp), S(1, 4.0d, 0d, ProgramPhase.Training),
                    S(1, 2.7d, 0d, ProgramPhase.Recovery), S(1, 4.0d, 0d, ProgramPhase.Training),
                    S(1, 2.7d, 0d, ProgramPhase.Recovery), S(1, 4.0d, 0d, ProgramPhase.Training),
                    S(1, 2.7d, 0d, ProgramPhase.Recovery), S(1, 4.0d, 0d, ProgramPhase.Training),
                    S(1, 2.7d, 0d, ProgramPhase.Recovery), S(1, 4.0d, 0d, ProgramPhase.Training),
                    S(1, 2.7d, 0d, ProgramPhase.Recovery), S(1, 2.7d, 0d, ProgramPhase.CoolDown),
                    S(1, 2.5d, 0d, ProgramPhase.CoolDown),
                    S(1, 2.3d, 0d, ProgramPhase.CoolDown), S(1, 2.1d, 0d, ProgramPhase.CoolDown),
                    S(1, 1.9d, 0d, ProgramPhase.CoolDown)
                }),
                ProgramDefinition.Create(ProgramIds.FatBurn, "FAT BURN", Combine(
                    WarmUpFive(),
                    new[]
                    {
                        S(5, 3.0d, 4d, ProgramPhase.Training), S(5, 2.8d, 1d, ProgramPhase.Recovery),
                        S(5, 3.0d, 4d, ProgramPhase.Training), S(5, 2.8d, 1d, ProgramPhase.Recovery)
                    },
                    CoolDownFive(2.8d, 2.6d, 2.3d, 2.1d, 1.9d))),
                ProgramDefinition.Create(ProgramIds.GluteBlast, "GLUTE BLAST", Combine(
                    WarmUpFive(),
                    new[]
                    {
                        S(5, 2.8d, 2d, ProgramPhase.Training), S(5, 2.7d, 4d, ProgramPhase.Training),
                        S(5, 2.5d, 6d, ProgramPhase.Training), S(5, 2.7d, 3d, ProgramPhase.Training),
                        S(1, 2.7d, 2d, ProgramPhase.CoolDown), S(1, 2.5d, 1d, ProgramPhase.CoolDown),
                        S(1, 2.3d, 0d, ProgramPhase.CoolDown), S(1, 2.1d, 0d, ProgramPhase.CoolDown),
                        S(1, 1.9d, 0d, ProgramPhase.CoolDown)
                    })),
                ProgramDefinition.Create(ProgramIds.RollingHills, "ROLLING HILLS", Combine(
                    WarmUpFive(),
                    new[]
                    {
                        S(3, 3.0d, 5d, ProgramPhase.Training), S(2, 3.1d, 1d, ProgramPhase.Recovery),
                        S(3, 3.0d, 5d, ProgramPhase.Training), S(2, 3.1d, 1d, ProgramPhase.Recovery),
                        S(3, 3.0d, 5d, ProgramPhase.Training), S(2, 3.1d, 1d, ProgramPhase.Recovery),
                        S(3, 3.0d, 5d, ProgramPhase.Training), S(2, 3.1d, 1d, ProgramPhase.Recovery)
                    },
                    CoolDownFive(3.1d, 2.8d, 2.5d, 2.2d, 1.9d))),
                ProgramDefinition.Create(ProgramIds.FiveKReady, "5K READY", Combine(
                    WarmUpFive(),
                    new[]
                    {
                        S(6, 4.5d, 1d, ProgramPhase.Training), S(1, 3.0d, 0d, ProgramPhase.Recovery),
                        S(6, 4.5d, 1d, ProgramPhase.Training), S(1, 3.0d, 0d, ProgramPhase.Recovery),
                        S(6, 4.5d, 1d, ProgramPhase.Training), S(1, 3.0d, 0d, ProgramPhase.Recovery),
                        S(6, 4.5d, 1d, ProgramPhase.Training), S(1, 3.0d, 0d, ProgramPhase.Recovery),
                        S(6, 4.5d, 1d, ProgramPhase.Training), S(1, 3.0d, 0d, ProgramPhase.Recovery)
                    },
                    CoolDownFive(3.0d, 2.7d, 2.4d, 2.1d, 1.9d))),
                ProgramDefinition.Create(ProgramIds.SpeedLab, "SPEED LAB", Combine(
                    new[]
                    {
                        S(1, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.1d, 0d, ProgramPhase.WarmUp),
                        S(1, 2.3d, 0d, ProgramPhase.WarmUp), S(1, 2.6d, 0d, ProgramPhase.WarmUp),
                        S(1, 2.8d, 0d, ProgramPhase.WarmUp), S(1, 3.1d, 0d, ProgramPhase.WarmUp),
                        S(1, 3.3d, 0d, ProgramPhase.WarmUp), S(1, 3.6d, 0d, ProgramPhase.WarmUp),
                        S(1, 3.8d, 0d, ProgramPhase.WarmUp), S(1, 4.0d, 0d, ProgramPhase.WarmUp),
                        S(2, 6.2d, 0d, ProgramPhase.Training), S(3, 3.1d, 0d, ProgramPhase.Recovery),
                        S(2, 6.2d, 0d, ProgramPhase.Training), S(3, 3.1d, 0d, ProgramPhase.Recovery),
                        S(2, 6.2d, 0d, ProgramPhase.Training), S(3, 3.1d, 0d, ProgramPhase.Recovery)
                    },
                    CoolDownFive(3.1d, 2.8d, 2.5d, 2.2d, 1.9d))),
                ProgramDefinition.Create(ProgramIds.Summit, "SUMMIT", Combine(
                    WarmUpFive(),
                    new[]
                    {
                        S(5, 3.0d, 2d, ProgramPhase.Training), S(5, 2.8d, 4d, ProgramPhase.Training),
                        S(5, 2.6d, 6d, ProgramPhase.Training), S(5, 2.4d, 8d, ProgramPhase.Training),
                        S(5, 2.5d, 6d, ProgramPhase.Training), S(5, 2.7d, 4d, ProgramPhase.Training),
                        S(5, 2.8d, 2d, ProgramPhase.Training), S(1, 2.8d, 1d, ProgramPhase.CoolDown),
                        S(1, 2.6d, 0d, ProgramPhase.CoolDown), S(1, 2.3d, 0d, ProgramPhase.CoolDown),
                        S(1, 2.1d, 0d, ProgramPhase.CoolDown), S(1, 1.9d, 0d, ProgramPhase.CoolDown)
                    })),
                ProgramDefinition.Create(ProgramIds.Endurance60, "ENDURANCE 60", Endurance60Segments()),
                ProgramDefinition.Create(ProgramIds.Endurance75, "ENDURANCE 75", Endurance75Segments()),
                ProgramDefinition.Create(ProgramIds.Endurance90, "ENDURANCE 90", Endurance90Segments())
            });
        }

        private static Dictionary<string, ProgramDefinition> CreateLookup(IEnumerable<ProgramDefinition> definitions)
        {
            var lookup = new Dictionary<string, ProgramDefinition>(StringComparer.Ordinal);
            foreach (var definition in definitions)
            {
                lookup.Add(definition.Id, definition);
            }

            return lookup;
        }

        private static ProgramSegment S(int minutes, double speedMph, double inclinePercent, ProgramPhase phase)
        {
            return new ProgramSegment(minutes * 60, speedMph, inclinePercent, phase);
        }

        private static ProgramSegment[] WarmUpFive()
        {
            return new[]
            {
                S(1, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.1d, 0d, ProgramPhase.WarmUp),
                S(1, 2.3d, 0d, ProgramPhase.WarmUp), S(1, 2.6d, 0d, ProgramPhase.WarmUp),
                S(1, 2.8d, 0d, ProgramPhase.WarmUp)
            };
        }

        private static ProgramSegment[] CoolDownFive(double first, double second, double third, double fourth, double fifth)
        {
            return new[]
            {
                S(1, first, 0d, ProgramPhase.CoolDown), S(1, second, 0d, ProgramPhase.CoolDown),
                S(1, third, 0d, ProgramPhase.CoolDown), S(1, fourth, 0d, ProgramPhase.CoolDown),
                S(1, fifth, 0d, ProgramPhase.CoolDown)
            };
        }

        private static ProgramSegment[] Endurance60Segments()
        {
            var segments = new List<ProgramSegment>();
            segments.AddRange(EnduranceWarmUp());
            segments.Add(S(40, 4.5d, 1d, ProgramPhase.Training));
            segments.AddRange(new[] { S(1, 4.5d, 0d, ProgramPhase.CoolDown), S(1, 4.2d, 0d, ProgramPhase.CoolDown), S(1, 3.9d, 0d, ProgramPhase.CoolDown), S(1, 3.6d, 0d, ProgramPhase.CoolDown), S(1, 3.3d, 0d, ProgramPhase.CoolDown), S(1, 3.0d, 0d, ProgramPhase.CoolDown), S(1, 2.7d, 0d, ProgramPhase.CoolDown), S(1, 2.4d, 0d, ProgramPhase.CoolDown), S(1, 2.2d, 0d, ProgramPhase.CoolDown), S(1, 1.9d, 0d, ProgramPhase.CoolDown) });
            return segments.ToArray();
        }

        private static ProgramSegment[] Endurance75Segments()
        {
            var segments = new List<ProgramSegment>();
            segments.AddRange(EnduranceWarmUp());
            segments.Add(S(55, 4.7d, 1d, ProgramPhase.Training));
            segments.AddRange(new[] { S(1, 4.7d, 0d, ProgramPhase.CoolDown), S(1, 4.3d, 0d, ProgramPhase.CoolDown), S(1, 4.0d, 0d, ProgramPhase.CoolDown), S(1, 3.7d, 0d, ProgramPhase.CoolDown), S(1, 3.4d, 0d, ProgramPhase.CoolDown), S(1, 3.1d, 0d, ProgramPhase.CoolDown), S(1, 2.8d, 0d, ProgramPhase.CoolDown), S(1, 2.5d, 0d, ProgramPhase.CoolDown), S(1, 2.2d, 0d, ProgramPhase.CoolDown), S(1, 1.9d, 0d, ProgramPhase.CoolDown) });
            return segments.ToArray();
        }

        private static ProgramSegment[] Endurance90Segments()
        {
            var segments = new List<ProgramSegment>();
            segments.AddRange(EnduranceWarmUp());
            segments.Add(S(70, 4.7d, 1d, ProgramPhase.Training));
            segments.AddRange(new[] { S(1, 4.7d, 0d, ProgramPhase.CoolDown), S(1, 4.3d, 0d, ProgramPhase.CoolDown), S(1, 4.0d, 0d, ProgramPhase.CoolDown), S(1, 3.7d, 0d, ProgramPhase.CoolDown), S(1, 3.4d, 0d, ProgramPhase.CoolDown), S(1, 3.1d, 0d, ProgramPhase.CoolDown), S(1, 2.8d, 0d, ProgramPhase.CoolDown), S(1, 2.5d, 0d, ProgramPhase.CoolDown), S(1, 2.2d, 0d, ProgramPhase.CoolDown), S(1, 1.9d, 0d, ProgramPhase.CoolDown) });
            return segments.ToArray();
        }

        private static ProgramSegment[] EnduranceWarmUp()
        {
            return new[]
            {
                S(1, 1.9d, 0d, ProgramPhase.WarmUp), S(1, 2.1d, 0d, ProgramPhase.WarmUp),
                S(1, 2.3d, 0d, ProgramPhase.WarmUp), S(1, 2.6d, 0d, ProgramPhase.WarmUp),
                S(1, 2.8d, 0d, ProgramPhase.WarmUp), S(1, 3.1d, 0d, ProgramPhase.WarmUp),
                S(1, 3.3d, 0d, ProgramPhase.WarmUp), S(1, 3.6d, 0d, ProgramPhase.WarmUp),
                S(1, 3.8d, 0d, ProgramPhase.WarmUp), S(1, 4.0d, 0d, ProgramPhase.WarmUp)
            };
        }

        private static ProgramSegment[] Combine(params ProgramSegment[][] groups)
        {
            var segments = new List<ProgramSegment>();
            foreach (var group in groups)
            {
                segments.AddRange(group);
            }

            return segments.ToArray();
        }
    }
}
