"""Observe the end of the current turn, then capture its final token telemetry."""
import json,subprocess,sys,time,os
from pathlib import Path
root=Path(__file__).resolve().parents[1]
folder=root/'docs/token-usage'
state=json.loads((folder/'checkpoints.json').read_text(encoding='utf-8'))
source=Path(state['session'])
status=folder/'completion-status.json'
def save(value): status.write_text(json.dumps(value,ensure_ascii=False,indent=2),encoding='utf-8')
save({'status':'waiting','scope':'本轮优化最终回复结束后刷新','timeout_seconds':300})
end=time.monotonic()+300
with source.open(encoding='utf-8') as f:
 f.seek(0,2)
 while time.monotonic()<end:
  pos=f.tell();line=f.readline()
  if not line or not line.endswith('\n'):
   f.seek(pos);time.sleep(1);continue
  try: event=json.loads(line)
  except json.JSONDecodeError:continue
  if event.get('type')=='event_msg' and event.get('payload',{}).get('type')=='task_complete':
   result=subprocess.run([sys.executable,str(root/'tools/record_tokens.py'),'验证收尾（含最终回复）'],cwd=root,capture_output=True,text=True,encoding='utf-8',env={**os.environ,'PYTHONIOENCODING':'utf-8'})
   save({'status':'complete' if result.returncode==0 else 'error','details':result.stdout.strip() if result.returncode==0 else result.stderr.strip()})
   break
 else:save({'status':'timeout','scope':'仅统计到最后检查点，请手动刷新以补齐最终回复用量'})
