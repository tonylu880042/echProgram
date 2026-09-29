using System;
using System.Collections.Generic;
using System.Collections.ObjectModel;

namespace Echelon.Programs
{
    /// <summary>A named fixed-duration treadmill program made from constant segments.</summary>
    public sealed class ProgramDefinition
    {
        private readonly ReadOnlyCollection<ProgramSegment> segments;
        private readonly ReadOnlyCollection<ProgramTarget> expandedTargets;

        private ProgramDefinition(string id, string name, IList<ProgramSegment> sourceSegments)
        {
            Id = id;
            Name = name;
            segments = new ReadOnlyCollection<ProgramSegment>(new List<ProgramSegment>(sourceSegments));

            long totalSeconds = 0L;
            foreach (var segment in segments)
            {
                if (segment == null)
                {
                    throw new ArgumentException("Segments cannot contain null values.", nameof(sourceSegments));
                }

                if (segment.DurationSeconds % 60 != 0)
                {
                    throw new ArgumentException("Every segment duration must contain whole minutes.", nameof(sourceSegments));
                }

                totalSeconds += segment.DurationSeconds;
                if (totalSeconds > int.MaxValue)
                {
                    throw new ArgumentException("Total duration is too large.", nameof(sourceSegments));
                }
            }

            if (totalSeconds == 0L || totalSeconds % 60L != 0L)
            {
                throw new ArgumentException("The total duration must contain whole minutes.", nameof(sourceSegments));
            }

            TotalSeconds = (int)totalSeconds;
            TotalMinutes = TotalSeconds / 60;
            var targets = new List<ProgramTarget>(TotalMinutes);
            var minuteIndex = 0;
            foreach (var segment in segments)
            {
                var segmentMinutes = segment.DurationSeconds / 60;
                for (var index = 0; index < segmentMinutes; index++)
                {
                    targets.Add(new ProgramTarget(minuteIndex, segment.Phase, segment.SpeedMph, segment.InclinePercent));
                    minuteIndex++;
                }
            }

            expandedTargets = new ReadOnlyCollection<ProgramTarget>(targets);
        }

        public string Id { get; private set; }
        public string Name { get; private set; }
        public int TotalSeconds { get; private set; }
        public int TotalMinutes { get; private set; }
        public IReadOnlyList<ProgramSegment> Segments { get { return segments; } }

        public static ProgramDefinition Create(string id, string name, IEnumerable<ProgramSegment> sourceSegments)
        {
            if (string.IsNullOrWhiteSpace(id))
            {
                throw new ArgumentException("Id is required.", nameof(id));
            }

            if (string.IsNullOrWhiteSpace(name))
            {
                throw new ArgumentException("Name is required.", nameof(name));
            }

            if (sourceSegments == null)
            {
                throw new ArgumentNullException(nameof(sourceSegments));
            }

            var copiedSegments = new List<ProgramSegment>(sourceSegments);
            if (copiedSegments.Count == 0)
            {
                throw new ArgumentException("At least one segment is required.", nameof(sourceSegments));
            }

            return new ProgramDefinition(id, name, copiedSegments);
        }

        public IReadOnlyList<ProgramTarget> ExpandPerMinute()
        {
            return expandedTargets;
        }

        public bool TryGetTargetAtSeconds(double elapsedSeconds, out ProgramTarget target)
        {
            target = null;
            if (double.IsNaN(elapsedSeconds) || double.IsInfinity(elapsedSeconds) || elapsedSeconds < 0d || elapsedSeconds >= TotalSeconds)
            {
                return false;
            }

            target = expandedTargets[(int)(elapsedSeconds / 60d)];
            return true;
        }
    }
}
