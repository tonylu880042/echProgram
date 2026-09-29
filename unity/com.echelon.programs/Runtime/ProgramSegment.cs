using System;

namespace Echelon.Programs
{
    /// <summary>A constant target held for a positive number of seconds.</summary>
    public sealed class ProgramSegment
    {
        public ProgramSegment(int durationSeconds, double speedMph, double inclinePercent, ProgramPhase phase)
        {
            if (durationSeconds <= 0)
            {
                throw new ArgumentOutOfRangeException(nameof(durationSeconds), "Duration must be positive.");
            }

            ValidateNonNegativeFinite(speedMph, nameof(speedMph));
            ValidateNonNegativeFinite(inclinePercent, nameof(inclinePercent));
            if (!Enum.IsDefined(typeof(ProgramPhase), phase))
            {
                throw new ArgumentOutOfRangeException(nameof(phase), "Phase is not supported.");
            }

            DurationSeconds = durationSeconds;
            SpeedMph = speedMph;
            InclinePercent = inclinePercent;
            Phase = phase;
        }

        public int DurationSeconds { get; private set; }
        public double SpeedMph { get; private set; }
        public double InclinePercent { get; private set; }
        public ProgramPhase Phase { get; private set; }
        public double SpeedMetersPerSecond { get { return SpeedMph * 0.44704d; } }

        private static void ValidateNonNegativeFinite(double value, string parameterName)
        {
            if (double.IsNaN(value) || double.IsInfinity(value) || value < 0d)
            {
                throw new ArgumentOutOfRangeException(parameterName, "Value must be finite and non-negative.");
            }
        }
    }
}
