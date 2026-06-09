-- 悬浮窗连接成功后自动执行，或在脚本编辑器手动运行
-- API：search / write / connect 等见 LuaBridge

print("默认脚本：搜索 DWORD 100")

if not is_connected() then
  print("未连接目标应用，请先通过悬浮窗连接")
  return
end

set_memory_area(AREA.JAVA_HEAP)
search("100", TYPE.DWORD)

local count = get_result_count()
print("搜索结果数量:", count)

local list = get_result_list()
if list and count > 0 then
  local show = count
  if show > 5 then
    show = 5
  end
  for i = 1, show do
    print(string.format("  [%d] 0x%X", i, list[i]))
  end
  if count > 5 then
    print("  ... 共", count, "个，仅显示前 5 个")
  end
end

print("默认脚本结束")
