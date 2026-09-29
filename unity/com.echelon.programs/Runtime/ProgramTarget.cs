namespace Echelon.Programs
{
    /// <summary>A one-minute immutable target expanded from a program segment.</summary>
    public sealed class ProgramTarget
    {
        internal ProgramTarget(int minuteIndex, ProgramPhase phase, double speedMph, double inclinePercent)
        {
            MinuteIndex = minuteIndex;
            StartSeconds = minuteIndex * 60;
            EndSeconds = StartSeconds + 60;
            SpeedMph = speedMph;
            InclinePercent = inclinePercent;
            Phase = phase;
        }

        public int MinuteIndex { get; private set; }
        public int StartSeconds { get; private set; }
        public int EndSeconds { get; private set; }
        public double SpeedMph { get; private set; }
        public double InclinePercent { get; private set; }
        public ProgramPhase Phase { get; private set; }
        public double SpeedMetersPerSecond { get { return SpeedMph * 0.44704d; } }
    }
}
