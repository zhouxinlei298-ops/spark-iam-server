SELECT DISTINCT project_code, initiation_code FROM (
   SELECT project_code, initiation_code FROM pt_project WHERE #{project_code}
   UNION
   SELECT project_code, initiation_code FROM pur_project WHERE #{project_code}
) AS combined;