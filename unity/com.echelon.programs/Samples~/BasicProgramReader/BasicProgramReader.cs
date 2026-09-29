using Echelon.Programs;
using UnityEngine;

namespace Echelon.Programs.Samples
{
    public sealed class BasicProgramReader : MonoBehaviour
    {
        [SerializeField] private string programId = ProgramIds.Summit;

        private void Start()
        {
            ProgramDefinition program;
            if (!ProgramCatalog.TryGet(programId, out program))
            {
                Debug.LogError("Unknown treadmill program id: " + programId);
                return;
            }

            Debug.Log(program.Name + " / " + program.TotalMinutes + " minutes");
            foreach (var target in program.ExpandPerMinute())
            {
                Debug.Log("Minute " + target.MinuteIndex + ": " + target.SpeedMph + " mph, " + target.InclinePercent + "% incline");
            }
        }
    }
}
