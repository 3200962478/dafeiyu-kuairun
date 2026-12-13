using System;
using System.Drawing;
using System.IO;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace DaFeiYu
{
    class MainForm : Form
    {
        private WebView2 web;
        private string baseDir;

        public MainForm()
        {
            baseDir = AppDomain.CurrentDomain.BaseDirectory;
            Text = "大肥鱼快跑";
            StartPosition = FormStartPosition.CenterScreen;
            Width = 1300;
            Height = 840;
            MinimumSize = new Size(960, 640);
            BackColor = Color.FromArgb(0x0B, 0x0F, 0x16);
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }

            web = new WebView2();
            web.Dock = DockStyle.Fill;
            Controls.Add(web);

            Load += OnLoaded;
        }

        private async void OnLoaded(object sender, EventArgs e)
        {
            try
            {
                Program.Log("loaded, creating env");
                string dataDir = Path.Combine(baseDir, "userdata");
                Directory.CreateDirectory(dataDir);
                CoreWebView2Environment env = await CoreWebView2Environment.CreateAsync(null, dataDir);
                await web.EnsureCoreWebView2Async(env);

                CoreWebView2Settings st = web.CoreWebView2.Settings;
                st.AreDefaultContextMenusEnabled = false;
                st.IsStatusBarEnabled = false;
                st.AreDevToolsEnabled = false;
                st.IsZoomControlEnabled = true;

                // 允许网页使用系统定位（实时定位）
                web.CoreWebView2.PermissionRequested += delegate (object s2, CoreWebView2PermissionRequestedEventArgs e2)
                {
                    if (e2.PermissionKind == CoreWebView2PermissionKind.Geolocation)
                    {
                        e2.State = CoreWebView2PermissionState.Allow;
                        Program.Log("geolocation permission allowed");
                    }
                };

                web.CoreWebView2.SetVirtualHostNameToFolderMapping(
                    "app.local", Path.Combine(baseDir, "app"), CoreWebView2HostResourceAccessKind.Allow);

                string view = "";
                foreach (string a in Environment.GetCommandLineArgs())
                {
                    if (a.StartsWith("--view=")) view = a.Substring(7);
                }
                string url = "https://app.local/index.html?v=" + Environment.TickCount + (view.Length > 0 ? "#" + view : "");
                Program.Log("navigating: " + url);
                web.CoreWebView2.Navigate(url);
            }
            catch (Exception ex)
            {
                Program.Log("init failed: " + ex);
                MessageBox.Show("界面加载失败：\r\n" + ex.Message + "\r\n\r\n" +
                                "如果提示缺少 WebView2 运行时，请安装 Microsoft Edge WebView2 Runtime。",
                                "大肥鱼快跑", MessageBoxButtons.OK, MessageBoxIcon.Error);
                Close();
            }
        }
    }

    static class Program
    {
        [STAThread]
        static void Main()
        {
            AppDomain.CurrentDomain.UnhandledException += (s, e) => Log("Unhandled: " + e.ExceptionObject);
            Application.ThreadException += (s, e) => { Log("Thread: " + e.Exception); };
            Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
            try
            {
                Log("start");
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.Run(new MainForm());
                Log("exit normal");
            }
            catch (Exception ex)
            {
                Log("Fatal: " + ex);
                MessageBox.Show(ex.ToString(), "大肥鱼快跑 启动失败");
            }
        }

        public static void Log(string msg)
        {
            try
            {
                File.AppendAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "log.txt"),
                    DateTime.Now.ToString("HH:mm:ss.fff") + "  " + msg + "\r\n");
            }
            catch { }
        }
    }
}
