# Servidor de atenuação de volume por programa (Windows). Iniciado pelo Jarvis; não precisa rodar à mão.
# Lê comandos de uma linha na entrada padrão:
#   ABAIXAR <fator 0..1> <pid do Jarvis>   -> multiplica o volume de todos os programas, menos o do Jarvis
#   RESTAURAR                              -> devolve o volume original de cada um
#   SAIR                                   -> restaura e encerra
# Se a entrada fechar (Jarvis encerrou), restaura e encerra sozinho.

$ErrorActionPreference = 'Stop'

Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Runtime.InteropServices;

public static class AtenuadorCoreAudio
{
    [ComImport, Guid("BCDE0395-E52F-467C-8E3D-C4579291692E")] class MMDeviceEnumeratorCom { }

    [ComImport, Guid("A95664D2-9614-4F35-A746-DE8DB63617E6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDeviceEnumerator
    {
        int EnumAudioEndpoints(int dataFlow, int stateMask, out IntPtr devices);
        int GetDefaultAudioEndpoint(int dataFlow, int role, out IMMDevice device);
    }

    [ComImport, Guid("D666063F-1587-4E43-81F1-B948E807363F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IMMDevice
    {
        int Activate(ref Guid iid, int clsCtx, IntPtr activationParams, [MarshalAs(UnmanagedType.IUnknown)] out object iface);
    }

    [ComImport, Guid("77AA99A0-1BD6-484F-8BC7-2C654C9A9B6F"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionManager2
    {
        int GetAudioSessionControl(IntPtr audioSessionGuid, int streamFlags, out IntPtr sessionControl);
        int GetSimpleAudioVolume(IntPtr audioSessionGuid, int streamFlags, out IntPtr audioVolume);
        int GetSessionEnumerator(out IAudioSessionEnumerator sessionEnum);
    }

    [ComImport, Guid("E2F5BB11-0570-40CA-ACDD-3AA01277DEE8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionEnumerator
    {
        int GetCount(out int count);
        int GetSession(int index, out IAudioSessionControl2 session);
    }

    [ComImport, Guid("BFB7FF88-7239-4FC9-8FA2-07C950BE9C6D"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IAudioSessionControl2
    {
        int GetState(out int state);
        int GetDisplayName([MarshalAs(UnmanagedType.LPWStr)] out string name);
        int SetDisplayName([MarshalAs(UnmanagedType.LPWStr)] string value, ref Guid eventContext);
        int GetIconPath([MarshalAs(UnmanagedType.LPWStr)] out string path);
        int SetIconPath([MarshalAs(UnmanagedType.LPWStr)] string value, ref Guid eventContext);
        int GetGroupingParam(out Guid groupingParam);
        int SetGroupingParam(ref Guid overrideValue, ref Guid eventContext);
        int RegisterAudioSessionNotification(IntPtr newNotifications);
        int UnregisterAudioSessionNotification(IntPtr newNotifications);
        int GetSessionIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string id);
        int GetSessionInstanceIdentifier([MarshalAs(UnmanagedType.LPWStr)] out string id);
        int GetProcessId(out uint pid);
        int IsSystemSoundsSession();
        int SetDuckingPreference(bool optOut);
    }

    [ComImport, Guid("87CE5498-68D6-44E5-9215-6DA47EF883D8"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface ISimpleAudioVolume
    {
        int SetMasterVolume(float level, ref Guid eventContext);
        int GetMasterVolume(out float level);
        int SetMute(bool mute, ref Guid eventContext);
        int GetMute(out bool mute);
    }

    static readonly Dictionary<string, float> originais = new Dictionary<string, float>();
    static Guid contexto = Guid.Empty;

    static List<IAudioSessionControl2> Sessoes()
    {
        var lista = new List<IAudioSessionControl2>();
        var enumerador = (IMMDeviceEnumerator)new MMDeviceEnumeratorCom();
        IMMDevice dispositivo;
        enumerador.GetDefaultAudioEndpoint(0, 1, out dispositivo); // eRender, eMultimedia
        Guid iid = typeof(IAudioSessionManager2).GUID;
        object gerenciadorObj;
        dispositivo.Activate(ref iid, 23, IntPtr.Zero, out gerenciadorObj);
        var gerenciador = (IAudioSessionManager2)gerenciadorObj;
        IAudioSessionEnumerator sessoes;
        gerenciador.GetSessionEnumerator(out sessoes);
        int total;
        sessoes.GetCount(out total);
        for (int i = 0; i < total; i++)
        {
            IAudioSessionControl2 s;
            sessoes.GetSession(i, out s);
            lista.Add(s);
        }
        return lista;
    }

    public static void Abaixar(float fator, uint pidDoJarvis)
    {
        foreach (var s in Sessoes())
        {
            uint pid;
            s.GetProcessId(out pid);
            if (pid == pidDoJarvis) continue;
            string id;
            s.GetSessionInstanceIdentifier(out id);
            var volume = (ISimpleAudioVolume)s;
            float atual;
            volume.GetMasterVolume(out atual);
            if (!originais.ContainsKey(id)) originais[id] = atual;
            volume.SetMasterVolume(originais[id] * fator, ref contexto);
        }
    }

    public static void Restaurar()
    {
        foreach (var s in Sessoes())
        {
            string id;
            s.GetSessionInstanceIdentifier(out id);
            float original;
            if (originais.TryGetValue(id, out original))
            {
                ((ISimpleAudioVolume)s).SetMasterVolume(original, ref contexto);
            }
        }
        originais.Clear();
    }
}
'@

function Tentar([scriptblock]$acao) { try { & $acao } catch { [Console]::Error.WriteLine($_.Exception.Message) } }

try {
    while ($null -ne ($linha = [Console]::In.ReadLine())) {
        $p = $linha.Trim().Split(' ')
        switch ($p[0]) {
            'ABAIXAR' {
                $fator = [single]::Parse($p[1], [Globalization.CultureInfo]::InvariantCulture)
                Tentar { [AtenuadorCoreAudio]::Abaixar($fator, [uint32]$p[2]) }
            }
            'RESTAURAR' { Tentar { [AtenuadorCoreAudio]::Restaurar() } }
            'SAIR' { return }
        }
    }
} finally {
    Tentar { [AtenuadorCoreAudio]::Restaurar() }
}
