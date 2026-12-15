"""Snapshot Codex telemetry, without copying conversation content or credentials."""
import argparse,csv,json
from datetime import datetime,timezone
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
DEST=ROOT/'docs/token-usage'
KEYS=['input_tokens','cached_input_tokens','output_tokens','reasoning_output_tokens','total_tokens']
p=argparse.ArgumentParser();p.add_argument('phase');p.add_argument('--session',type=Path);args=p.parse_args()
DEST.mkdir(parents=True,exist_ok=True)
state_path=DEST/'checkpoints.json'
state=json.loads(state_path.read_text(encoding='utf-8')) if state_path.exists() else {'checkpoints':[]}
if args.session: session=args.session
elif state.get('session'): session=Path(state['session'])
else:
 raise SystemExit('First use requires --session <path-to-your-rollout.jsonl>; no unrelated chats are scanned.')
records=[];baseline=None;latest=None
with session.open(encoding='utf-8') as f:
 for line in f:
  try: obj=json.loads(line)
  except json.JSONDecodeError: continue
  payload=obj.get('payload',{})
  if payload.get('type')=='token_count' and payload.get('info'):
   latest={'timestamp':obj.get('timestamp'),'usage':payload['info']['total_token_usage']};records.append(latest)
  # Start at the completed usage event immediately before this optimization request.
  if obj.get('type')=='response_item' and payload.get('role')=='user':
   content=str(payload.get('content',''))
   if '现在对app的页面进行优化' in content: baseline=latest
if not latest: raise SystemExit('No measured token usage in this session; no estimates written.')
if not state['checkpoints']:
 state['session']=str(session)
 state['checkpoints'].append({'phase':'优化任务起点（最后已完成请求）',**(baseline or latest)})
state['checkpoints'].append({'phase':args.phase,**latest})
state['refreshed_at']=datetime.now(timezone.utc).isoformat()
state_path.write_text(json.dumps(state,ensure_ascii=False,indent=2),encoding='utf-8')
public={'source':'Codex token_count.info.total_token_usage','checkpoints':state['checkpoints'],'refreshed_at':state['refreshed_at']}
(DEST/'checkpoints-public.json').write_text(json.dumps(public,ensure_ascii=False,indent=2),encoding='utf-8')
with (DEST/'stages.csv').open('w',encoding='utf-8-sig',newline='') as f:
 writer=csv.DictWriter(f,fieldnames=['phase','from_utc','to_utc',*KEYS]);writer.writeheader()
 for before,after in zip(state['checkpoints'],state['checkpoints'][1:]):
  delta={k:after['usage'].get(k,0)-before['usage'].get(k,0) for k in KEYS}
  if any(v<0 for v in delta.values()): raise SystemExit('Cumulative counters reset; review session boundaries manually.')
  writer.writerow({'phase':after['phase'],'from_utc':before['timestamp'],'to_utc':after['timestamp'],**delta})
# Retain only telemetry within this run, never raw conversation messages.
start=state['checkpoints'][0]['timestamp']
(DEST/'events.jsonl').write_text(''.join(json.dumps(r,ensure_ascii=False)+'\n' for r in records if r['timestamp']>=start),encoding='utf-8')
print(json.dumps({'phase':args.phase,'measured_through':latest['timestamp'],'usage':latest['usage']},ensure_ascii=False))
