using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Text;
using System.Threading;
using System.Windows.Forms;

internal static class PortableLauncher
{
    [STAThread]
    private static int Main(string[] arguments)
    {
        string directory = Path.Combine(Path.GetTempPath(), "InkRelay-" + Guid.NewGuid().ToString("N"));
        try
        {
            Directory.CreateDirectory(directory);
            using (Stream payload = Assembly.GetExecutingAssembly().GetManifestResourceStream("InkRelay.zip"))
            using (var archive = new ZipArchive(payload, ZipArchiveMode.Read))
                archive.ExtractToDirectory(directory);

            var launch = new ProcessStartInfo
            {
                FileName = Path.Combine(directory, "InkRelay.exe"),
                Arguments = string.Join(" ", arguments.Select(QuoteArgument)),
                WorkingDirectory = Environment.CurrentDirectory,
                UseShellExecute = false
            };
            using (Process app = Process.Start(launch))
            {
                app.WaitForExit();
                return app.ExitCode;
            }
        }
        catch (Exception error)
        {
            MessageBox.Show(error.Message, "InkRelay could not start", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
        finally
        {
            RemoveTemporaryFiles(directory);
        }
    }

    private static string QuoteArgument(string argument)
    {
        // Windows command-line quoting doubles the backslashes that precede a quote.
        var quoted = new StringBuilder().Append('"');
        int backslashes = 0;
        foreach (char character in argument)
        {
            if (character == '\\')
            {
                backslashes++;
                continue;
            }

            quoted.Append('\\', character == '"' ? 2 * backslashes + 1 : backslashes);
            quoted.Append(character);
            backslashes = 0;
        }
        return quoted.Append('\\', 2 * backslashes).Append('"').ToString();
    }

    private static void RemoveTemporaryFiles(string directory)
    {
        if (!Directory.Exists(directory))
            return;

        for (int attempt = 0; attempt < 5; attempt++)
        {
            try
            {
                Directory.Delete(directory, true);
                return;
            }
            catch (IOException)
            {
                Thread.Sleep(200);
            }
            catch (UnauthorizedAccessException)
            {
                Thread.Sleep(200);
            }
        }
    }
}
