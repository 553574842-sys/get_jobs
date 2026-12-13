"""Opt-in live local API checks. Every supplied task and metric is synthetic."""
from pathlib import Path
import sys
import hashlib, json, re, time, urllib.request, urllib.error

OUT=Path('C:/Users/55357/OneDrive/文档/ChatGPT/CV/outputs/GetJobs-经历生成实测-20261122')
OUT.mkdir(parents=True,exist_ok=True)
BASE='http://127.0.0.1:8787/api/resumes'
def call(path,body=None,timeout=220):
    data=None if body is None else json.dumps(body,ensure_ascii=False).encode('utf-8')
    request=urllib.request.Request(BASE+path,data=data,headers={'Content-Type':'application/json','Origin':'http://127.0.0.1:8787'})
    try:
        with urllib.request.urlopen(request,timeout=timeout) as response:
            return response.status,response.read(),response.headers.get('Content-Type','')
    except urllib.error.HTTPError as error:
        return error.code,error.read(),error.headers.get('Content-Type','')

cases=[
    {'id':'01-causalens','company':'causaLens','source':'https://causalens.com/news/causalens-launches-revolutionary-ai-agents-platform-for-decision-making-at-the-causal-ai-conference-in-london',
     'jd':'AI应用产品经理：拆解用户任务，设计知识检索与工具调用，定义事实引用、低置信度回退、评测集、指标口径和原型验收。',
     'projects':[
       ('知识检索练习（causaLens背景，独立模拟）','整理知识查询、引用回看和拒答三类合成需求；设计检索、引用卡片与空召回流程，交付PRD、交互原型和验收清单。合成50题的引用完整率由60%到86%（30/50到43/50）；另20道不可回答合成问题的拒答率由40%到80%（8/20到16/20）。'),
       ('经营诊断练习（causaLens背景，独立模拟）','搭建经营异常、库存、内容与广告的模拟分析原型，定义台账字段和工具调用输入，交付归因树、工具参数与优先级清单。合成20个经营问题的归因覆盖率由55%到85%（11/20到17/20）；另20个异常样例的定位通过率由65%到90%（13/20到18/20）。') ]},
    {'id':'02-synthesia','company':'Synthesia','source':'https://www.synthesia.io/',
     'jd':'AI视频产品经理：梳理脚本到视频任务，设计异步任务状态和失败恢复，构建字幕与术语审校反馈，定义用户操作原型与评测口径。',
     'projects':[
       ('脚本生成练习（Synthesia背景，独立模拟）','设计输入脚本、视频模板、生成队列和恢复入口，梳理参数缺失与上游超时状态，交付任务状态图和原型。合成50条脚本的字段完整率由66%到90%（33/50到45/50）；20个合成失败任务的恢复成功率由50%到85%（10/20到17/20）。'),
       ('多语审校练习（Synthesia背景，独立模拟）','搭建字幕回看、术语标记与反馈分流原型，整理问题类型和二次复核步骤，交付术语表、审校清单及问题台账。合成50句字幕的术语一致率由72%到94%（36/50到47/50）；50个合成反馈的闭环率由60%到88%（30/50到44/50）。') ]},
    {'id':'03-docling','company':'Red Hat','source':'https://github.com/docling-project/docling',
     'jd':'AI文档产品经理：设计文档结构化结果的可视校验、元素定位和编辑，明确检索引用、不可回答边界与版本恢复，组织固定样本验收。',
     'projects':[
       ('文档编辑练习（Red Hat背景，独立模拟）','设计结构化文档元素选择、标识传递、编辑预览与撤销，梳理表格误选及定位异常，交付交互原型、错误分类和验收清单。合成50个元素的定位通过率由70%到92%（35/50到46/50）；20个合成编辑任务的完成率由50%到80%（10/20到16/20）。'),
       ('知识入库练习（Docling参考，独立模拟）','设计文档切分、引用锚点与不可回答回退，建立合成问题评测集并记录失败原因，交付引用结构和复核规则。合成50个答案的正确引用率由60%到90%（30/50到45/50）；20道不可回答合成问题的拒答通过率由45%到85%（9/20到17/20）。') ]},
]

status,workspace,_=call('')
assert status==200
documents=json.loads(workspace)['documents']
original=next(d for d in documents if d['id']=='d35b0cc3-413f-4329-8b02-5cfc4e75d6c7')
original_hash=hashlib.sha256(original['content'].encode()).hexdigest()
results=[]
for case in cases:
    if len(sys.argv)>1 and case['id'] not in sys.argv[1:]: continue
    folder=OUT/case['id'];folder.mkdir(exist_ok=True)
    experience='姓名：流程测试候选人（独立模拟，非真实任职）。\n性质：以下工作、样本和全部指标都是合成测试设定，没有实习、雇佣或合作经历。企业名称只用于公开业务背景，不声称项目为企业实际项目。\n企业背景：'+case['company']+'；岗位练习方向：AI产品经理（模拟）。\n'
    for name,body in case['projects']:
        experience+='\n项目：'+name+'\n'+body+'\n'
    request={'jd':case['jd'],'experience':experience,'cases':'公开背景参考：['+case['company']+'官方资料]('+case['source']+')。只借鉴任务拆解，任职、任务和数据均为上述独立模拟。'}
    (folder/'输入材料.json').write_text(json.dumps(request,ensure_ascii=False,indent=2),encoding='utf-8')
    print('START '+case['id']+' actual GPT generation',flush=True)
    started=time.monotonic()
    code,data,_=call('/experience/draft',request)
    elapsed=round(time.monotonic()-started,2)
    result={'id':case['id'],'generationStatus':code,'generationSeconds':elapsed,'actualModelCall':True,'synthetic':True}
    if code!=200:
        result['error']=data.decode('utf-8','replace')
        results.append(result)
        (folder/'结果.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
        print('FAIL '+case['id']+' '+str(code)+' '+result['error'],flush=True)
        continue
    markdown=data.decode('utf-8')
    (folder/'模型生成.md').write_text(markdown,encoding='utf-8')
    body=re.split(r'^##\s*核验底稿\s*$',markdown,flags=re.M)[0]
    result['companyPreserved']=case['company'] in body
    result['simulationPreserved']='模拟' in body or '合成' in body
    result['originalProjectNamesPreserved']=all(name in body for name,_ in case['projects'])
    qcode,qbytes,_=call('/project-quality',{'content':body})
    quality=json.loads(qbytes)
    result['qualityStatus']=qcode
    result['quality']=quality
    vcode,vbytes,_=call('/experience/validate',{'title':'独立模拟流程测试','markdown':markdown,'experience':experience})
    result['validateStatus']=vcode
    if vcode!=200:result['validateError']=vbytes.decode('utf-8','replace')
    pcode,pbytes,_=call('/experience/pdf',{'title':case['company']+'背景_独立模拟测试','markdown':markdown,'experience':experience},timeout=90)
    result['pdfStatus']=pcode
    if pcode==200:
        assert pbytes.startswith(b'%PDF')
        (folder/(case['company'].replace(' ','')+'_独立模拟测试.pdf')).write_bytes(pbytes)
        result['pdfBytes']=len(pbytes)
    else:result['pdfError']=pbytes.decode('utf-8','replace')
    result['passed']=all([result['companyPreserved'],result['simulationPreserved'],result['originalProjectNamesPreserved'],quality.get('passed'),vcode==200,pcode==200])
    results.append(result)
    (folder/'结果.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(('PASS ' if result['passed'] else 'FAIL ')+case['id']+' generated '+str(elapsed)+'s; PDF '+str(pcode),flush=True)
    (OUT/'全流程结果.json').write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding='utf-8')

_,after,_=call('')
original_after=next(d for d in json.loads(after)['documents'] if d['id']==original['id'])
unchanged=original_after['revision']==original['revision'] and hashlib.sha256(original_after['content'].encode()).hexdigest()==original_hash
assert unchanged
(OUT/'全流程结果.json').write_text(json.dumps({'cases':results,'originalResumeUnchanged':unchanged,'noDocumentWrites':True},ensure_ascii=False,indent=2),encoding='utf-8')
print('DONE original resume unchanged; output '+str(OUT),flush=True)
